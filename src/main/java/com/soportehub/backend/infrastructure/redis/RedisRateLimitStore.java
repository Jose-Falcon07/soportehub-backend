package com.soportehub.backend.infrastructure.redis;

import java.time.Duration;
import java.util.List;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import com.soportehub.backend.infrastructure.security.RateLimitStore;

/**
 * Contadores de límite de peticiones en Redis. Claves: sh:rate:ip:{ip},
 * sh:rate:user:{usuario}, sh:rate:heavy:{usuario}.
 * El contador vive en Redis (y no en la memoria de la aplicación) para que, si
 * hay varias instancias detrás de un
 * balanceador, el límite sea UNO solo y no se multiplique por cada instancia.
 */
@Component
public class RedisRateLimitStore implements RateLimitStore {

  // Se ejecuta DENTRO de Redis de forma atómica: sumar y poner el vencimiento no
  // se pueden separar.
  // (Si fueran dos comandos y la app cayera en medio, la clave quedaría sin
  // vencimiento y bloquearía para siempre.)
  private static final RedisScript<Long> INCREMENT = new DefaultRedisScript<>("""
      local count = redis.call('INCR', KEYS[1])
      if count == 1 or redis.call('TTL', KEYS[1]) < 0 then
          redis.call('EXPIRE', KEYS[1], ARGV[1])
      end
      return count
      """, Long.class);

  private final StringRedisTemplate redis;

  public RedisRateLimitStore(StringRedisTemplate redis) {
    this.redis = redis;
  }

  @Override
  public long increment(String key, Duration window) {
    Long count = redis.execute(INCREMENT, List.of(key), String.valueOf(window.toSeconds()));
    return count == null ? 1 : count;
  }

  @Override
  public long secondsUntilReset(String key) {
    Long ttl = redis.getExpire(key);
    return ttl == null || ttl < 1 ? 1 : ttl;
  }
}
