package com.krasimirkolchev.userservice.service;

import com.krasimirkolchev.userservice.dto.UserResponse;

import java.util.List;

public interface AdminService {
    void assignUserRole(String userId, String role);

    void disableUser(String userId);

    List<UserResponse> getUsers();
}
