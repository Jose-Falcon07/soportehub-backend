package com.soportehub.backend.organization.dto;

public record RegisterOrganizationCommand(String name, String adminName, String adminEmail) {
}