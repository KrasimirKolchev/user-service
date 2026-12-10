package com.krasimirkolchev.userservice.service;

import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.dto.UpdateUserRequest;
import com.krasimirkolchev.userservice.dto.UserResponse;

public interface UserService {

    UserResponse getUserByKeycloakId(String keycloakId);

    UserResponse createUser(CreateUserRequest request);

    UserResponse updateUser(String keycloakId, UpdateUserRequest request);
}
