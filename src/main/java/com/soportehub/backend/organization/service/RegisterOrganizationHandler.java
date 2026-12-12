package com.soportehub.backend.organization.service;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.soportehub.backend.domain.event.UserInvitedEvent;
import com.soportehub.backend.domain.exception.BusinessRuleException;
import com.soportehub.backend.infrastructure.redis.InvitationTokenStore;
import com.soportehub.backend.organization.dto.RegisterOrganizationCommand;
import com.soportehub.backend.organization.entity.Organization;
import com.soportehub.backend.organization.repository.OrganizationRepository;
import com.soportehub.backend.role.entity.Role;
import com.soportehub.backend.role.entity.RoleName;
import com.soportehub.backend.role.repository.RoleRepository;
import com.soportehub.backend.user.entity.User;
import com.soportehub.backend.user.repository.UserRepository;

@Service
public class RegisterOrganizationHandler {

  private final OrganizationRepository organizations;
  private final UserRepository users;
  private final RoleRepository roles;
  private final InvitationTokenStore tokens;
  private final ApplicationEventPublisher events;

  public RegisterOrganizationHandler(OrganizationRepository organizations, UserRepository users,
      RoleRepository roles, InvitationTokenStore tokens,
      ApplicationEventPublisher events) {
    this.organizations = organizations;
    this.users = users;
    this.roles = roles;
    this.tokens = tokens;
    this.events = events;
  }

  /**
   * Crea la empresa, su primer administrador (INVITED) y la invitación, todo en
   * UNA transacción.
   */
  @PreAuthorize("hasRole('SUPER_ADMIN')")
  @Transactional
  public UUID handle(RegisterOrganizationCommand cmd) {
    if (isBlank(cmd.name()) || isBlank(cmd.adminName()) || isBlank(cmd.adminEmail())) {
      throw new BusinessRuleException("Todos los campos son obligatorios");
    }
    if (users.existsByEmail(cmd.adminEmail().trim().toLowerCase())) {
      throw new BusinessRuleException("Ya existe un usuario con ese correo");
    }
    Organization org = organizations.save(new Organization(cmd.name()));
    Role adminRole = roles.findByName(RoleName.COMPANY_ADMIN)
        .orElseThrow(() -> new IllegalStateException("Falta el rol COMPANY_ADMIN en la base de datos"));
    User admin = users.save(User.invited(org.getId(), cmd.adminEmail(), cmd.adminName(), adminRole));
    String token = tokens.create(admin.getId());
    events.publishEvent(new UserInvitedEvent(admin.getEmail(), admin.getFullName(), token));
    return org.getId();
  }

  private boolean isBlank(String s) {
    return s == null || s.isBlank();
  }
}