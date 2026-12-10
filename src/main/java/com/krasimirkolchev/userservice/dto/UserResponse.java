package com.krasimirkolchev.userservice.dto;

import java.time.Instant;

public record UserResponse(
        String id,
        String username,
        String email,
        String firstName,
        String lastName,
        Instant createdAt,
        Instant updatedAt) {
}
