package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.userservice.common.KeycloakTestClient;
import com.krasimirkolchev.userservice.dto.AssignRoleRequest;
import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.persistence.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminRoleAssignmentIntegrationTests extends BaseIntegrationTest {

    @Test
    void assignRole_whenAdmin_shouldAssignRoleInKeycloak() throws Exception {
        CreateUserRequest request = createUserRequest();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        User user = userRepository.findAll()
                .stream()
                .findFirst()
                .orElseThrow();

        assertThat(user.getKeycloakId()).isNotBlank();

        AssignRoleRequest roleRequest = new AssignRoleRequest("ADMIN");
        String token = new KeycloakTestClient(keycloak.getAuthServerUrl(), objectMapper).loginAdmin();

        mockMvc.perform(put("/api/admin/users/{userId}/roles", user.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(roleRequest)))
                .andExpect(status().isOk());


    }
}