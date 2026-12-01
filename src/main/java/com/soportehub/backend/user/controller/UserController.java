package com.soportehub.backend.user.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.soportehub.backend.infrastructure.security.TenantContext;
import com.soportehub.backend.invitation.service.InvitationService;
import com.soportehub.backend.role.entity.RoleName;
import com.soportehub.backend.user.repository.UserRepository;

/**
 * Usuarios de la empresa del administrador (la empresa siempre sale del token).
 */
@Controller
@RequestMapping("/users")
@PreAuthorize("hasRole('COMPANY_ADMIN')")
public class UserController {

  private final UserRepository users;
  private final InvitationService invitations;

  public UserController(UserRepository users, InvitationService invitations) {
    this.users = users;
    this.invitations = invitations;
  }

  @GetMapping
  public String page(Model model) {
    model.addAttribute("users", users.findByOrganizationIdOrderByFullName(TenantContext.require()));
    model.addAttribute("roles",
        List.of(RoleName.SUPERVISOR, RoleName.AGENT, RoleName.REQUESTER, RoleName.COMPANY_ADMIN));
    return "users";
  }

  @PostMapping
  public String invite(@RequestParam String fullName, @RequestParam String email, @RequestParam RoleName role) {
    invitations.inviteToMyCompany(fullName, email, role);
    return "redirect:/users";
  }
}
