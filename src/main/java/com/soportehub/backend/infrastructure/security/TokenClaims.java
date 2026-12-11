package com.soportehub.backend.infrastructure.security;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.soportehub.backend.role.entity.RoleName;

/**
 * Lo que el token trae adentro, ya descifrado y verificado. organizationId es
 * null para el Super Administrador.
 */
public record TokenClaims(String id, UUID userId, UUID organizationId, Set<RoleName> roles, Instant expiresAt) {
}
