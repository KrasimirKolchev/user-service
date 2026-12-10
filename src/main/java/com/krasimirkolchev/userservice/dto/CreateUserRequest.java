package com.krasimirkolchev.userservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank
        @Size(min = 6, max = 18)
        String username,
        @NotBlank
        @Size(min = 8, max = 16)
        String password,
        @NotBlank
        String firstName,
        @NotBlank
        String lastName,
        @Email
        String email) {
}
