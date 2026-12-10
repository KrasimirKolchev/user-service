package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.persistence.User;
import com.krasimirkolchev.userservice.persistence.UserRepository;
import com.krasimirkolchev.userservice.service.UserEventOutboxService;
import com.krasimirkolchev.userservice.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.UserRepresentation;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.createUserRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

class UserTransactionIntegrationTest extends BaseIntegrationTest {
    @Autowired
    private UserService userService;
    @MockitoSpyBean
    private UserRepository userRepositorySpy;
    @MockitoSpyBean
    private UserEventOutboxService userEventOutboxService;
    @Autowired
    private Keycloak keycloak;

    @BeforeEach
    void setUp() {
        Mockito.reset(userRepositorySpy);
    }

    @Test
    void shouldRollbackDatabaseAndDeleteKeycloakUserWhenDatabaseCreationFails() {
        CreateUserRequest request = createUserRequest();

        String username = request.username();
        String email = request.email();

        doThrow(new RuntimeException("Database failure"))
                .when(userRepositorySpy)
                .saveAndFlush(any(User.class));

        assertThatThrownBy(() -> userService.createUser(request))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Failed to create user");

        verify(userRepositorySpy).saveAndFlush(any(User.class));

        assertThat(userRepository.findAll()).isEmpty();
        assertThat(outboxEventRepository.findAll()).isEmpty();

        List<UserRepresentation> keycloakUsers = keycloak.realm("fintech-test").users().search(username);

        assertThat(keycloakUsers).noneMatch(user -> username.equals(user.getUsername()));
        assertThat(keycloakUsers).noneMatch(user -> email.equals(user.getEmail()));
    }

    @Test void shouldRollbackUserAndDeleteKeycloakUserWhenOutboxCreationFails() {
        CreateUserRequest request = createUserRequest();
        doThrow(new RuntimeException("Simulated outbox failure"))
                .when(userEventOutboxService)
                .save(anyString(), anyString(), any() );

        assertThatThrownBy(() -> userService.createUser(request))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Failed to create user");

        verify(userEventOutboxService)
                .save(anyString(), anyString(), any());

        assertThat(userRepository.findAll()).isEmpty();
        assertThat(outboxEventRepository.findAll()).isEmpty();
        assertThat(outboxEventRepository.findAll()).isEmpty();

        List<UserRepresentation> keycloakUsers = keycloak.realm("fintech-test")
                .users()
                .search(request.username());

        assertThat(keycloakUsers).noneMatch(user -> request.username().equals(user.getUsername()));
        assertThat(keycloakUsers).noneMatch(user -> request.email().equals(user.getEmail()));
    }
}