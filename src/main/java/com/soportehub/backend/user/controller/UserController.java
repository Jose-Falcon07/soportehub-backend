package com.soportehub.backend.user.controller;

import java.util.Arrays;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.soportehub.backend.infrastructure.security.TenantContext;
import com.soportehub.backend.role.entity.RoleName;
import com.soportehub.backend.user.dto.InviteUserCommand;
import com.soportehub.backend.user.repository.UserRepository;
import com.soportehub.backend.user.service.InviteUserHandler;

@Controller
@RequestMapping("/users")
@PreAuthorize("hasRole('COMPANY_ADMIN')")
public class UserController {

  private final UserRepository users;
  private final InviteUserHandler invite;

  public UserController(UserRepository users, InviteUserHandler invite) {
    this.users = users;
    this.invite = invite;
  }

  @GetMapping
  public String list(Model model) {
    model.addAttribute("users", users.findByOrganizationIdOrderByFullName(TenantContext.require()));
    model.addAttribute("roles", Arrays.stream(RoleName.values()).filter(r -> r != RoleName.SUPER_ADMIN).toList());
    return "users";
  }

  @PostMapping
  public String invite(@RequestParam String fullName, @RequestParam String email, @RequestParam RoleName role) {
    invite.handle(new InviteUserCommand(fullName, email, role));
    return "redirect:/users";
  }
}