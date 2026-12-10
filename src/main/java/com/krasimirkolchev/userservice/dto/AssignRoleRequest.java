package com.krasimirkolchev.userservice.dto;

import jakarta.validation.constraints.NotBlank;

public record AssignRoleRequest(@NotBlank String role) {
}
