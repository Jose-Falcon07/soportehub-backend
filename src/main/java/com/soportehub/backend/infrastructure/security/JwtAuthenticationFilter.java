package com.soportehub.backend.infrastructure.security;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Lee el token (cookie o cabecera Bearer) en cada petición, lo descifra y deja
 * listo al usuario y su empresa.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JweTokenService tokenService;
    private final TokenRevocationStore revocations;

    public JwtAuthenticationFilter(JweTokenService tokenService, TokenRevocationStore revocations) {
        this.tokenService = tokenService;
        this.revocations = revocations;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            String token = readToken(request);
            if (token != null) {
                authenticate(token);
            }
            chain.doFilter(request, response);
        } finally {
            // NO es opcional: el servidor reutiliza los hilos y si no se limpia,
            // la siguiente petición podría heredar la empresa de la anterior.
            TenantContext.clear();
        }
    }

    private void authenticate(String token) {
        try {
            TokenClaims claims = tokenService.parse(token);
            if (revocations.isRevoked(claims.id())) {
                return; // sesión cerrada: se trata como si no hubiera token
            }
            AuthenticatedUser user = new AuthenticatedUser(claims.userId(), claims.organizationId(),
                    claims.id(), claims.expiresAt(), claims.roles());
            List<GrantedAuthority> authorities = claims.roles().stream()
                    .map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r.name())).toList();

            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(user, null, authorities));
            TenantContext.set(claims.organizationId());
        } catch (InvalidTokenException e) {
            // Token ilegible, alterado o vencido: seguimos sin autenticar; SecurityConfig
            // responderá 401 o redirigirá
        }
    }

    private String readToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (AuthCookies.NAME.equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }
}
