package com.soportehub.backend.infrastructure.security;

/**
 * El token no se pudo descifrar, la firma no coincide, está mal formado o ya
 * venció.
 */
public class InvalidTokenException extends RuntimeException {

  public InvalidTokenException(String message) {
    super(message);
  }

  public InvalidTokenException(String message, Throwable cause) {
    super(message, cause);
  }
}
