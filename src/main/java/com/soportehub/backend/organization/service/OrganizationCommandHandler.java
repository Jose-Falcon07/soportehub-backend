package com.soportehub.backend.organization.service;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.soportehub.backend.domain.exception.BusinessRuleException;
import com.soportehub.backend.invitation.service.InvitationService;
import com.soportehub.backend.organization.entity.Organization;
import com.soportehub.backend.organization.repository.OrganizationRepository;

@Service
public class OrganizationCommandHandler {

  private final OrganizationRepository organizations;
  private final InvitationService invitations;

  public OrganizationCommandHandler(OrganizationRepository organizations, InvitationService invitations) {
    this.organizations = organizations;
    this.invitations = invitations;
  }

  /**
   * Crea la empresa y deja invitado a su primer administrador, todo en una sola
   * transacción.
   */
  @PreAuthorize("hasRole('SUPER_ADMIN')")
  @Transactional
  public void create(String name, String adminName, String adminEmail) {
    if (name == null || name.isBlank()) {
      throw new BusinessRuleException("El nombre de la empresa es obligatorio");
    }
    Organization org = organizations.save(new Organization(name));
    invitations.inviteCompanyAdmin(org.getId(), adminName, adminEmail);
  }
}
