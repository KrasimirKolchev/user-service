package com.krasimirkolchev.userservice.unitTests;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krasimirkolchev.apicommon.security.KeycloakRoleConverter;
import com.krasimirkolchev.userservice.config.SecurityConfig;
import com.krasimirkolchev.userservice.controller.AdminController;
import com.krasimirkolchev.userservice.dto.AssignRoleRequest;
import com.krasimirkolchev.userservice.service.AdminServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest
@Import({SecurityConfig.class, AdminController.class})
@ContextConfiguration(classes = TestApplication.class)
class AdminControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private AdminServiceImpl adminService;
    @MockitoBean
    JwtDecoder jwtDecoder;
    @MockitoBean
    private KeycloakRoleConverter keycloakRoleConverter;
    private static final String USER_ID = "user-id";

    @Test
    void assignRole_shouldAssignRole() throws Exception {
        AssignRoleRequest request = new AssignRoleRequest("ADMIN");

        mockMvc.perform(put("/api/admin/users/{userId}/roles", USER_ID)
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(adminService).assignUserRole(USER_ID, "ADMIN");
    }

    @Test
    void assignRole_whenUserIsNotAdmin_shouldReturnForbidden() throws Exception {
        AssignRoleRequest request = new AssignRoleRequest("ADMIN");

        mockMvc.perform(put("/api/admin/users/{userId}/roles", USER_ID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        verify(adminService, never()).assignUserRole(USER_ID, "ADMIN");
    }

    @Test
    void assignRole_whenRoleIsBlank_shouldReturnBadRequest() throws Exception {
        AssignRoleRequest request = new AssignRoleRequest("");

        mockMvc.perform(put("/api/admin/users/{userId}/roles", USER_ID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        verify(adminService, never()).assignUserRole(USER_ID, "ADMIN");
    }

    @Test
    void disableUser_whenAdmin_shouldDisableUser() throws Exception {
        mockMvc.perform(patch("/api/admin/users/{userId}/disable", USER_ID)
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNoContent());

        verify(adminService).disableUser(USER_ID);
    }

    @Test
    void disableUser_whenUser_shouldReturnForbidden() throws Exception {
        mockMvc.perform(patch("/api/admin/users/{userId}", USER_ID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        verify(adminService, never()).disableUser(USER_ID);
    }

    @Test
    void disableUser_whenNotAuthenticated_shouldReturnUnauthorized() throws Exception {
        mockMvc.perform(patch("/api/admin/users/{userId}", USER_ID))
                .andExpect(status().isUnauthorized());

        verify(adminService, never()).disableUser(USER_ID);
    }
}