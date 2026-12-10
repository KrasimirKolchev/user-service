package com.krasimirkolchev.userservice.controller;

import com.krasimirkolchev.userservice.dto.AssignRoleRequest;
import com.krasimirkolchev.userservice.dto.UserResponse;
import com.krasimirkolchev.userservice.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final AdminService adminService;

    @Autowired
    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @PutMapping("/users/{userId}/roles")
    @ResponseStatus(HttpStatus.OK)
    public void assignRole(@PathVariable String userId, @Valid @RequestBody AssignRoleRequest request) {
        adminService.assignUserRole(userId, request.role());
    }

    @PatchMapping("/users/{userId}/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disableUser(@PathVariable String userId) {
        adminService.disableUser(userId);
    }

    @GetMapping("/users")
    @ResponseStatus(HttpStatus.OK)
    public List<UserResponse> getUsers() {
        return adminService.getUsers();
    }
}
