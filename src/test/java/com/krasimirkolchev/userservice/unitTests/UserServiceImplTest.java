package com.krasimirkolchev.userservice.unitTests;

import com.krasimirkolchev.userservice.common.UserTestsCommon;
import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.dto.UpdateUserRequest;
import com.krasimirkolchev.userservice.dto.UserResponse;
import com.krasimirkolchev.userservice.exception.UserAlreadyExistException;
import com.krasimirkolchev.userservice.exception.UserNotFoundException;
import com.krasimirkolchev.userservice.mapper.UserMapper;
import com.krasimirkolchev.userservice.messaging.EventService;
import com.krasimirkolchev.userservice.persistence.User;
import com.krasimirkolchev.userservice.persistence.UserRepository;
import com.krasimirkolchev.userservice.service.KeycloakService;
import com.krasimirkolchev.userservice.service.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private KeycloakService keycloakService;
    @Mock
    private EventService eventService;
    @InjectMocks
    private UserServiceImpl userService;
    private User user;

    @BeforeEach
    void setUp() {
        user = UserTestsCommon.createUser(true);
    }

    @Test
    void getUserByKeycloakId_whenUserExists_shouldReturnUserResponse() {
        UserResponse response = new UserResponse(
                USER_ID,
                USERNAME,
                EMAIL,
                FIRST_NAME,
                LAST_NAME,
                CREATED_AT,
                UPDATED_AT
        );

        when(userRepository.findUserByKeycloakIdAndDeletedFalse(KEYCLOAK_ID))
                .thenReturn(Optional.of(user));

        when(userMapper.toResponse(user)).thenReturn(response);

        UserResponse result = userService.getUserByKeycloakId(KEYCLOAK_ID);

        assertThat(result).isEqualTo(response);

        verify(userRepository).findUserByKeycloakIdAndDeletedFalse(KEYCLOAK_ID);
        verify(userMapper).toResponse(user);
    }

    @Test
    void getUserByKeycloakId_whenUserNotExists_shouldThrowException() {
        when(userRepository.findUserByKeycloakIdAndDeletedFalse(KEYCLOAK_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserByKeycloakId(KEYCLOAK_ID))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining(KEYCLOAK_ID);

        verify(userMapper, never()).toResponse(any());
    }

    @Test
    void createUser_shouldCreatesUserPublishEventAndReturnUserResponse() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();

        UserResponse response =
                new UserResponse(
                        USER_ID,
                        USERNAME,
                        EMAIL,
                        FIRST_NAME,
                        LAST_NAME,
                        CREATED_AT,
                        UPDATED_AT
                );

        when(userRepository.existsByUsername(request.username())).thenReturn(false);
        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(keycloakService.createUser(request)).thenReturn(KEYCLOAK_ID);
        when(userRepository.saveAndFlush(any(User.class))).thenReturn(user);
        when(userMapper.toResponse(user)).thenReturn(response);

        UserResponse result = userService.createUser(request);

        assertThat(result).isEqualTo(response);

        verify(keycloakService).createUser(request);
        verify(userRepository).saveAndFlush(any(User.class));
        verify(eventService).publishUserCreated(user);
    }

    @Test
    void createUser_whenUsernameExist_thenThrowException() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();

        when(userRepository.existsByUsername(request.username())).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(request))
                .isInstanceOf(UserAlreadyExistException.class);

        verify(userRepository, never()).save(any());
        verify(keycloakService, never()).createUser(any());
    }

    @Test
    void createUser_whenEmailExist_thenThrowException() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();

        when(userRepository.existsByEmail(request.email())).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(request))
                .isInstanceOf(UserAlreadyExistException.class);

        verify(userRepository, never()).save(any());
        verify(keycloakService, never()).createUser(any());
    }

    @Test
    void createUser_whenDbFails_ShouldDeleteKeycloakUser() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();

        when(userRepository.existsByUsername(request.username())).thenReturn(false);
        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(keycloakService.createUser(request)).thenReturn(KEYCLOAK_ID);
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new RuntimeException("DB Error"));

        assertThatThrownBy(() -> userService.createUser(request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to create user");

        verify(keycloakService).deleteUser(KEYCLOAK_ID);
    }

    @Test
    void createUser_whenKeycloakFails_shouldNotSaveUser() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();

        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(keycloakService.createUser(request)).thenThrow(new RuntimeException("Keycloak unavailable"));

        assertThatThrownBy(() -> userService.createUser(request))
                .isInstanceOf(RuntimeException.class);

        verify(userRepository, never()).save(any());
        verify(eventService, never()).publishUserCreated(any());
    }

    @Test
    void updateUser_shouldUpdateUserAndReturnResponse() {
        UpdateUserRequest request = UserTestsCommon.updateUserRequest();
        UserResponse response =
                new UserResponse(
                        USER_ID,
                        USERNAME,
                        "UpdatedJohn",
                        "UpdatedDoe",
                        "updated@test.com",
                        CREATED_AT,
                        UPDATED_AT
                );

        when(userRepository.findUserByKeycloakIdAndDeletedFalse(KEYCLOAK_ID)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(userMapper.toResponse(any(User.class))).thenReturn(response);

        UserResponse result = userService.updateUser(KEYCLOAK_ID, request);

        assertThat(result).isEqualTo(response);
        assertThat(user.getFirstName()).isEqualTo("UpdatedJohn");
        assertThat(user.getLastName()).isEqualTo("UpdatedDoe");
        assertThat(user.getEmail()).isEqualTo("updated@test.com");

        verify(userRepository).save(user);
        verify(keycloakService).updateUser(KEYCLOAK_ID, request);
        verify(userMapper).toResponse(user);
    }

    @Test
    void updateUser_whenUserDoesNotExist_shouldThrowException() {
        when(userRepository.findUserByKeycloakIdAndDeletedFalse(KEYCLOAK_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.updateUser(KEYCLOAK_ID, UserTestsCommon.updateUserRequest()))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining(KEYCLOAK_ID);

        verify(userRepository, never()).save(any());
        verify(keycloakService, never()).updateUser(any(), any());
    }

    @Test
    void updateUser_whenEmailAlreadyExist_shouldThrowException() {
        UpdateUserRequest request = UserTestsCommon.updateUserRequest();
        when(userRepository.findUserByKeycloakIdAndDeletedFalse(KEYCLOAK_ID)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail(request.email())).thenReturn(true);

        assertThatThrownBy(() -> userService.updateUser(KEYCLOAK_ID, UserTestsCommon.updateUserRequest()))
                .isInstanceOf(UserAlreadyExistException.class)
                .hasMessageContaining(request.email());

        verify(userRepository, never()).save(any());
        verify(keycloakService, never()).updateUser(any(), any());
    }

}