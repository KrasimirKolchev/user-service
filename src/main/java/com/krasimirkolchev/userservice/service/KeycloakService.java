package com.krasimirkolchev.userservice.service;

import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.dto.UpdateUserRequest;

public interface KeycloakService {
    String createUser(CreateUserRequest request);

    void updateUser(String keycloakId, UpdateUserRequest request);

    void deleteUser(String keycloakId);

    void assignRole(String keycloakId, String role);

    void disableUser(String keycloakId);
}
