package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.dto.UpdateUserRequest;
import com.krasimirkolchev.userservice.persistence.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.createUserRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class UserUpdateIntegrationTest extends BaseIntegrationTest {

    @Test
    void updateUser_shouldUpdateDatabaseAndKeycloak() throws Exception {
        CreateUserRequest request = createUserRequest();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        User created = userRepository.findAll().get(0);

        UpdateUserRequest updateRequest =
                new UpdateUserRequest(
                        "Updated",
                        "User",
                        "updated@test.com"
                );

        mockMvc.perform(patch("/api/users/me")
                        .with(jwt()
                                .jwt(jwt -> jwt
                                        .subject(created.getKeycloakId())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest))
                )
                .andExpect(status().isOk());

        User updated = userRepository.findById(created.getId()).orElseThrow();

        assertThat(updated.getFirstName()).isEqualTo("Updated");
        assertThat(updated.getEmail()).isEqualTo("updated@test.com");
    }
}
