package com.krasimirkolchev.userservice.unitTests;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krasimirkolchev.userservice.config.SecurityConfig;
import com.krasimirkolchev.userservice.controller.AuthController;
import com.krasimirkolchev.userservice.dto.CreateUserRequest;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@WebMvcTest
@Import({SecurityConfig.class, AuthController.class})
@ContextConfiguration(classes = TestApplication.class)
class AuthControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    JwtDecoder jwtDecoder;
    @MockitoBean
    private UserService userService;

    @Test
    void register_whenValid_shouldCreateUser() throws Exception {
        CreateUserRequest request = createUserRequest();
        UserResponse response = new UserResponse(
                USER_ID,
                USERNAME,
                EMAIL,
                FIRST_NAME,
                LAST_NAME,
                CREATED_AT,
                UPDATED_AT
        );

        when(userService.createUser(request)).thenReturn(response);

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(USER_ID))
                .andExpect(jsonPath("$.username").value(USERNAME))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.firstName").value(FIRST_NAME))
                .andExpect(jsonPath("$.lastName").value(LAST_NAME));

        verify(userService).createUser(eq(request));
    }

    @Test
    void register_whenUsernameTooShort_shouldReturnBadRequest() throws Exception {
        CreateUserRequest request = new CreateUserRequest(
                "abc",
                PASSWORD,
                FIRST_NAME,
                LAST_NAME,
                EMAIL
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_whenPasswordTooShort_shouldReturnBadRequest() throws Exception {
        CreateUserRequest request = new CreateUserRequest(
                USERNAME,
                "123",
                FIRST_NAME,
                LAST_NAME,
                EMAIL
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_whenRequiredFieldMissing_shouldReturnBadRequest() throws Exception {
        CreateUserRequest request = new CreateUserRequest(
                USERNAME,
                PASSWORD,
                "",
                LAST_NAME,
                EMAIL
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_whenEmailInvalid_shouldReturnBadRequest() throws Exception {
        CreateUserRequest request = new CreateUserRequest(
                USERNAME,
                PASSWORD,
                FIRST_NAME,
                LAST_NAME,
                "invalid"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}