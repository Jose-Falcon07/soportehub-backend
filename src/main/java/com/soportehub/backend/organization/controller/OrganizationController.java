package com.soportehub.backend.organization.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.soportehub.backend.organization.repository.OrganizationRepository;
import com.soportehub.backend.organization.service.OrganizationCommandHandler;

/** Solo el Super Administrador (no pertenece a ninguna empresa). */
@Controller
@RequestMapping("/organizations")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class OrganizationController {

  private final OrganizationRepository organizations;
  private final OrganizationCommandHandler handler;

  public OrganizationController(OrganizationRepository organizations, OrganizationCommandHandler handler) {
    this.organizations = organizations;
    this.handler = handler;
  }

  @GetMapping
  public String page(Model model) {
    model.addAttribute("organizations", organizations.findAll());
    return "organizations";
  }

  @PostMapping
  public String create(@RequestParam String name, @RequestParam String adminName,
      @RequestParam String adminEmail) {
    handler.create(name, adminName, adminEmail);
    return "redirect:/organizations";
  }
}
