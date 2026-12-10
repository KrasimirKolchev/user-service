package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.userservice.common.KeycloakTestClient;
import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.persistence.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.createUserRequest;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserSecurityIntegrationTest extends BaseIntegrationTest {

    @Test
    void getCurrentUser_withoutJwt_shouldReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getCurrentUser_withValidUserJwt_shouldReturnOk() throws Exception {
        CreateUserRequest request = createUserRequest();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        User created = userRepository.findAll().get(0);

        mockMvc.perform(get("/api/users/me")
                        .with(jwt()
                                .jwt(jwt -> jwt
                                        .subject(created.getKeycloakId())
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(created.getUsername()));
    }

    @Test
    void adminEndpoint_withUserRole_shouldReturnForbidden() throws Exception {
        CreateUserRequest request = createUserRequest();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        User created = userRepository.findAll().get(0);

        mockMvc.perform(put("/api/admin/users/{id}/roles", created.getId())
                        .with(jwt()
                                .jwt(jwt -> jwt.subject(created.getKeycloakId()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"USER"}
                                """)
                )
                .andExpect(status().isForbidden());
    }


    @Test
    void adminEndpoint_withAdminRole_shouldPassSecurity() throws Exception {
        String token = new KeycloakTestClient(keycloak.getAuthServerUrl(), objectMapper).loginAdmin();

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

    }

}
