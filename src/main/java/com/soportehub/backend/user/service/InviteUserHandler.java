package com.soportehub.backend.user.service;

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
import com.soportehub.backend.user.dto.InviteUserCommand;
import com.soportehub.backend.user.entity.User;
import com.soportehub.backend.user.repository.UserRepository;

@Service
public class InviteUserHandler {

  private final UserRepository users;
  private final RoleRepository roles;
  private final InvitationTokenStore tokens;
  private final ApplicationEventPublisher events;

  public InviteUserHandler(UserRepository users, RoleRepository roles, InvitationTokenStore tokens,
      ApplicationEventPublisher events) {
    this.users = users;
    this.roles = roles;
    this.tokens = tokens;
    this.events = events;
  }

  @PreAuthorize("hasRole('COMPANY_ADMIN')")
  @Transactional
  public void handle(InviteUserCommand cmd) {
    UUID org = TenantContext.require(); // la empresa sale del token, NO del formulario
    if (cmd.role() == null || cmd.role() == RoleName.SUPER_ADMIN) {
      throw new BusinessRuleException("Rol no permitido");
    }
    if (cmd.email() == null || cmd.email().isBlank() || cmd.fullName() == null || cmd.fullName().isBlank()) {
      throw new BusinessRuleException("El nombre y el correo son obligatorios");
    }
    if (users.existsByEmail(cmd.email().trim().toLowerCase())) {
      throw new BusinessRuleException("Ya existe un usuario con ese correo");
    }
    Role role = roles.findByName(cmd.role()).orElseThrow(() -> new BusinessRuleException("Rol no permitido"));
    User user = users.save(User.invited(org, cmd.email(), cmd.fullName(), role));
    String token = tokens.create(user.getId());
    events.publishEvent(new UserInvitedEvent(user.getEmail(), user.getFullName(), token));
  }
}