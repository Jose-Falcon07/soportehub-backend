package com.soportehub.backend.infrastructure.security;

import java.time.Duration;

/**
 * Contador de peticiones por clave. La implementación real vive en Redis; en
 * las pruebas se usa una en memoria.
 */
public interface RateLimitStore {

  /**
   * Suma 1 al contador de la clave y devuelve el valor nuevo. Si es la primera
   * petición, inicia la ventana.
   */
  long increment(String key, Duration window);

  /** Segundos que faltan para que el contador se reinicie (mínimo 1). */
  long secondsUntilReset(String key);
}
