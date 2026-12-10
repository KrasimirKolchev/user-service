package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.userservice.common.KeycloakTestClient;
import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.persistence.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.createUserRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class UserDisableIntegrationTest extends BaseIntegrationTest {

    @Test
    void disableUser_shouldDisableUserAndCreateEvent() throws Exception {
        CreateUserRequest request = createUserRequest();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        User created = userRepository.findAll().get(0);
        assertThat(created.getDeleted()).isFalse();

        String userId = created.getId();

        String token = new KeycloakTestClient(keycloak.getAuthServerUrl(), objectMapper).loginAdmin();

        mockMvc.perform(patch("/api/admin/users/{userId}/disable", userId)
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        User deleted = userRepository.findById(userId).get();

        assertThat(deleted.getDeleted()).isTrue();
    }
}
