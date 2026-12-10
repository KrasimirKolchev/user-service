package com.krasimirkolchev.userservice.unitTests;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krasimirkolchev.userservice.config.SecurityConfig;
import com.krasimirkolchev.userservice.controller.UserController;
import com.krasimirkolchev.userservice.dto.UpdateUserRequest;
import com.krasimirkolchev.userservice.dto.UserResponse;
import com.krasimirkolchev.userservice.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest
@Import({SecurityConfig.class, UserController.class})
@ContextConfiguration(classes = TestApplication.class)
class UserControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    JwtDecoder jwtDecoder;
    @MockitoBean
    private UserService userService;

    @Test
    void getCurrentUser_shouldReturnUser() throws Exception {
        UserResponse response = new UserResponse(
                USER_ID,
                USERNAME,
                EMAIL,
                FIRST_NAME,
                LAST_NAME,
                CREATED_AT,
                UPDATED_AT);

        when(userService.getUserByKeycloakId(KEYCLOAK_ID)).thenReturn(response);

        mockMvc.perform(get("/api/users/me")
                        .with(jwt().jwt(jwt -> jwt.subject(KEYCLOAK_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(USER_ID))
                .andExpect(jsonPath("$.username").value(USERNAME))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.firstName").value(FIRST_NAME))
                .andExpect(jsonPath("$.lastName").value(LAST_NAME));

        verify(userService).getUserByKeycloakId(KEYCLOAK_ID);
    }

    @Test
    void updateUser_shouldUpdateUser() throws Exception {
        UpdateUserRequest request =
                new UpdateUserRequest(
                        "UpJohn",
                        "Updated",
                        "john@test.com"
                );

        UserResponse response = new UserResponse(
                USER_ID,
                USERNAME,
                "john@test.com",
                "UpJohn",
                "Updated",
                CREATED_AT,
                UPDATED_AT);

        when(userService.updateUser(KEYCLOAK_ID, request)).thenReturn(response);

        mockMvc.perform(patch("/api/users/me")
                        .with(jwt().jwt(jwt -> jwt.subject(KEYCLOAK_ID)))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(USER_ID))
                .andExpect(jsonPath("$.username").value(USERNAME))
                .andExpect(jsonPath("$.email").value("john@test.com"))
                .andExpect(jsonPath("$.firstName").value("UpJohn"))
                .andExpect(jsonPath("$.lastName").value("Updated"));

        verify(userService).updateUser(eq(KEYCLOAK_ID), eq(request));
    }

    @Test
    void updateUser_whenInvalidRequest_shouldReturnBadRequest() throws Exception {
        UpdateUserRequest request = new UpdateUserRequest("Asd", "Dsa", "invalid");

        mockMvc.perform(patch("/api/users/me")
                        .with(jwt()
                                .jwt(jwt -> jwt.subject(KEYCLOAK_ID)))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}