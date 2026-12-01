package com.soportehub.backend.user.dto;

import com.soportehub.backend.role.entity.RoleName;

public record InviteUserCommand(String fullName, String email, RoleName role) {
}