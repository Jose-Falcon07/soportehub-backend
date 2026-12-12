package com.soportehub.backend.infrastructure.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.text.ParseException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.nimbusds.jose.EncryptionMethod;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.JWEHeader;
import com.nimbusds.jose.JWEObject;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.DirectDecrypter;
import com.nimbusds.jose.crypto.DirectEncrypter;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.soportehub.backend.role.entity.RoleName;
import com.soportehub.backend.user.entity.User;

/**
 * Token de sesión JWE (Fase 3): un JWT FIRMADO y luego CIFRADO ("JWT anidado").
 *
 * claims -> firmar (JWS, HS256) -> cifrar (JWE, dir + A256GCM) -> cookie
 * HttpOnly
 *
 * Qué ganamos frente al JWS de la Fase 2: el contenido (usuario, empresa y
 * roles) ya no se puede leer sin la llave
 * del servidor; antes cualquiera podía decodificar el token en base64.
 *
 * Con una sola variable (JWT_SECRET) se derivan TRES llaves distintas, una por
 * propósito: nunca se usa la misma
 * llave para firmar, cifrar y calcular el token CSRF.
 */
@Service
public class JweTokenService {

  private final byte[] signingKey; // 32 bytes: firma HS256
  private final byte[] encryptionKey; // 32 bytes: cifrado AES-256-GCM
  private final byte[] csrfKey; // 32 bytes: token CSRF
  private final long expirationMinutes;

  public JweTokenService(@Value("${app.jwt.secret}") String secret,
      @Value("${app.jwt.expiration-minutes:60}") long expirationMinutes) {
    byte[] master = secret.getBytes(StandardCharsets.UTF_8);
    if (master.length < 32) {
      throw new IllegalStateException("JWT_SECRET debe tener al menos 32 caracteres");
    }
    this.signingKey = derive(master, "signing");
    this.encryptionKey = derive(master, "encryption");
    this.csrfKey = derive(master, "csrf");
    this.expirationMinutes = expirationMinutes;
  }

  /** El jti (identificador único) permite revocar el token al cerrar sesión. */
  public String generate(User user) {
    try {
      Instant now = Instant.now();
      JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
          .jwtID(UUID.randomUUID().toString())
          .subject(user.getId().toString())
          .claim("roles", user.getRoleNames().stream().map(Enum::name).toList())
          .issueTime(Date.from(now))
          .expirationTime(Date.from(now.plus(expirationMinutes, ChronoUnit.MINUTES)));
      if (user.getOrganizationId() != null) {
        claims.claim("org", user.getOrganizationId().toString());
      }

      // 1) Firmar: garantiza que nadie alteró el contenido
      SignedJWT signed = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
      signed.sign(new MACSigner(signingKey));

      // 2) Cifrar el JWT ya firmado: garantiza que nadie puede leerlo (cty=JWT marca
      // que va anidado)
      JWEObject jwe = new JWEObject(
          new JWEHeader.Builder(JWEAlgorithm.DIR, EncryptionMethod.A256GCM).contentType("JWT").build(),
          new Payload(signed));
      jwe.encrypt(new DirectEncrypter(encryptionKey));
      return jwe.serialize();
    } catch (JOSEException e) {
      throw new IllegalStateException("No se pudo generar el token de sesión", e);
    }
  }

  /**
   * Descifra, verifica la firma y la vigencia. Cualquier fallo lanza
   * InvalidTokenException.
   */
  public TokenClaims parse(String token) {
    try {
      // Un JWE compacto tiene 5 partes. Un JWS firmado (3 partes) NO se acepta: evita
      // ataques de degradación.
      JWEObject jwe = JWEObject.parse(token);
      jwe.decrypt(new DirectDecrypter(encryptionKey)); // si alguien lo alteró, aquí falla (GCM autentica)

      SignedJWT signed = jwe.getPayload().toSignedJWT();
      if (signed == null || !signed.verify(new MACVerifier(signingKey))) {
        throw new InvalidTokenException("La firma del token no es válida");
      }
      JWTClaimsSet claims = signed.getJWTClaimsSet();

      Date expiration = claims.getExpirationTime();
      if (expiration == null || expiration.toInstant().isBefore(Instant.now())) {
        throw new InvalidTokenException("El token venció");
      }
      String org = claims.getStringClaim("org");
      List<String> rawRoles = claims.getStringListClaim("roles");
      Set<RoleName> roles = rawRoles == null ? Set.of()
          : rawRoles.stream().map(RoleName::valueOf).collect(Collectors.toSet());

      return new TokenClaims(claims.getJWTID(), UUID.fromString(claims.getSubject()),
          org == null ? null : UUID.fromString(org), roles, expiration.toInstant());
    } catch (ParseException | JOSEException | IllegalArgumentException e) {
      throw new InvalidTokenException("Token inválido", e);
    }
  }

  /**
   * Token CSRF derivado del jti de la sesión: HMAC(llave CSRF, jti). No se guarda
   * en ninguna cookie extra;
   * el servidor lo recalcula en cada petición. Un atacante no puede calcularlo
   * porque no conoce la llave.
   */
  public String csrfTokenFor(String jti) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(csrfKey, jti));
  }

  /**
   * Derivación sencilla con HMAC-SHA256: misma entrada, distinto propósito, llave
   * distinta.
   */
  private static byte[] derive(byte[] master, String purpose) {
    return hmac(master, "soportehub:" + purpose);
  }

  private static byte[] hmac(byte[] key, String data) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(key, "HmacSHA256"));
      return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }
}
