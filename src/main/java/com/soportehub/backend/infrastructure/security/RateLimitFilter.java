package com.soportehub.backend.infrastructure.security;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.soportehub.backend.infrastructure.config.RateLimitProperties;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Límite de peticiones para /api/** con contadores en Redis (ventana fija de 1
 * minuto por defecto).
 *
 * Sin autenticar -> sh:rate:ip:{ip} (60 por minuto)
 * Autenticado -> sh:rate:user:{usuario} (300 por minuto)
 * Operación cara -> sh:rate:heavy:{usuario} (20 por minuto, además del
 * anterior)
 *
 * Al pasarse responde 429 con Retry-After. Siempre informa X-RateLimit-Limit y
 * X-RateLimit-Remaining.
 */
public class RateLimitFilter extends OncePerRequestFilter {

  private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

  /** Listas con SQL y filtros: las consultas más costosas de la API. */
  private static final Set<String> HEAVY_PATHS = Set.of("/api/v1/tickets/inbox", "/api/v1/tickets/queue",
      "/api/v1/tickets/my-tickets");

  private record Bucket(String key, RateLimitProperties.Rule rule) {
  }

  private final RateLimitStore store;
  private final RateLimitProperties limits;

  public RateLimitFilter(RateLimitStore store, RateLimitProperties limits) {
    this.store = store;
    this.limits = limits;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !limits.isEnabled() || !request.getRequestURI().startsWith("/api/");
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    long remaining = Long.MAX_VALUE;
    int limit = 0;
    try {
      for (Bucket bucket : bucketsFor(request)) {
        long count = store.increment(bucket.key(), bucket.rule().getWindow());
        int max = bucket.rule().getMaxRequests();
        if (count > max) {
          reject(response, max, store.secondsUntilReset(bucket.key()));
          return;
        }
        if (max - count < remaining) { // los encabezados informan del límite más cercano a agotarse
          remaining = max - count;
          limit = max;
        }
      }
    } catch (DataAccessException e) {
      // Si Redis cae, la API sigue funcionando sin límite (decisión del equipo:
      // priorizar disponibilidad)
      log.warn("Redis no responde: no se aplica el límite de peticiones");
      chain.doFilter(request, response);
      return;
    }
    response.setHeader("X-RateLimit-Limit", String.valueOf(limit));
    response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));
    chain.doFilter(request, response);
  }

  private List<Bucket> bucketsFor(HttpServletRequest request) {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
      List<Bucket> buckets = new ArrayList<>();
      buckets.add(new Bucket("sh:rate:user:" + user.userId(), limits.getUser()));
      if (isHeavy(request)) {
        buckets.add(new Bucket("sh:rate:heavy:" + user.userId(), limits.getHeavy()));
      }
      return buckets;
    }
    // getRemoteAddr y no el encabezado X-Forwarded-For: ese encabezado lo puede
    // inventar el cliente.
    // Detrás de un proxy de confianza se activa server.forward-headers-strategy y
    // Spring ya entrega la IP real.
    return List.of(new Bucket("sh:rate:ip:" + request.getRemoteAddr(), limits.getIp()));
  }

  private boolean isHeavy(HttpServletRequest request) {
    return "GET".equals(request.getMethod()) && HEAVY_PATHS.contains(request.getRequestURI());
  }

  private void reject(HttpServletResponse response, int limit, long retryAfterSeconds) throws IOException {
    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
    response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
    response.setHeader("X-RateLimit-Limit", String.valueOf(limit));
    response.setHeader("X-RateLimit-Remaining", "0");
    response.setContentType("application/json;charset=UTF-8");
    response.getWriter().write("{\"status\":429,\"message\":\"Demasiadas peticiones. Intenta de nuevo en "
        + retryAfterSeconds + " segundos\"}");
  }
}
