package com.soportehub.backend.invitation.service;

import java.util.Locale;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.soportehub.backend.domain.event.UserInvitedEvent;
import com.soportehub.backend.domain.exception.BusinessRuleException;
import com.soportehub.backend.infrastructure.redis.InvitationTokenStore;
import com.soportehub.backend.infrastructure.security.TenantContext;
import com.soportehub.backend.role.entity.Role;
import com.soportehub.backend.role.entity.RoleName;
import com.soportehub.backend.role.repository.RoleRepository;
import com.soportehub.backend.user.entity.User;
import com.soportehub.backend.user.repository.UserRepository;

/**
 * Crea usuarios en estado INVITED (sin contraseña), guarda el token de un solo
 * uso en Redis (48 h)
 * y publica el evento; el correo sale DESPUÉS de confirmar la transacción
 * (InvitationEmailListener).
 */
@Service
public class InvitationService {

  private final UserRepository users;
  private final RoleRepository roles;
  private final InvitationTokenStore tokens;
  private final ApplicationEventPublisher events;

  public InvitationService(UserRepository users, RoleRepository roles, InvitationTokenStore tokens,
      ApplicationEventPublisher events) {
    this.users = users;
    this.roles = roles;
    this.tokens = tokens;
    this.events = events;
  }

  /**
   * El administrador de una empresa invita gente a SU empresa (la empresa sale
   * del token, no del formulario).
   */
  @PreAuthorize("hasRole('COMPANY_ADMIN')")
  @Transactional
  public void inviteToMyCompany(String fullName, String email, RoleName role) {
    if (role == RoleName.SUPER_ADMIN) {
      throw new BusinessRuleException("Rol no válido");
    }
    create(TenantContext.require(), fullName, email, role);
  }

  /**
   * El Super Administrador invita al primer administrador de una empresa recién
   * creada.
   */
  @PreAuthorize("hasRole('SUPER_ADMIN')")
  @Transactional
  public void inviteCompanyAdmin(UUID organizationId, String fullName, String email) {
    create(organizationId, fullName, email, RoleName.COMPANY_ADMIN);
  }

  private void create(UUID organizationId, String fullName, String email, RoleName roleName) {
    if (fullName == null || fullName.isBlank()) {
      throw new BusinessRuleException("El nombre es obligatorio");
    }
    if (email == null || !email.contains("@")) {
      throw new BusinessRuleException("El correo no es válido");
    }
    String normalized = email.trim().toLowerCase(Locale.ROOT);
    if (users.existsByEmail(normalized)) {
      throw new BusinessRuleException("Ya existe un usuario con ese correo");
    }
    Role role = roles.findByName(roleName).orElseThrow(() -> new BusinessRuleException("Rol no válido"));

    User user = users.save(User.invited(organizationId, normalized, fullName, role));
    String token = tokens.create(user.getId());
    events.publishEvent(new UserInvitedEvent(user.getEmail(), user.getFullName(), token));
  }
}
