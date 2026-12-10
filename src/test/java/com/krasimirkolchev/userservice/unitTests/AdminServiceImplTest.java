package com.krasimirkolchev.userservice.unitTests;

import com.krasimirkolchev.userservice.common.UserTestsCommon;
import com.krasimirkolchev.userservice.exception.UserNotFoundException;
import com.krasimirkolchev.userservice.messaging.EventService;
import com.krasimirkolchev.userservice.persistence.User;
import com.krasimirkolchev.userservice.persistence.UserRepository;
import com.krasimirkolchev.userservice.service.AdminServiceImpl;
import com.krasimirkolchev.userservice.service.KeycloakService;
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
class AdminServiceImplTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private KeycloakService keycloakService;
    @Mock
    private EventService eventService;
    @InjectMocks
    private AdminServiceImpl adminService;

    private User user;

    @BeforeEach
    void setUp() {
        user = UserTestsCommon.createUser(true);
    }

    @Test
    void assignUserRole_whenUserPresent_shouldAssignRoleAndPublishEvent() {
        String role = "ADMIN";
        when(userRepository.findUserByIdAndDeletedFalse(USER_ID)).thenReturn(Optional.of(user));

        adminService.assignUserRole(USER_ID, role);

        verify(userRepository).findUserByIdAndDeletedFalse(USER_ID);
        verify(keycloakService).assignRole(user.getKeycloakId(), role);
        verify(eventService).publishRoleChanged(user, role);
        verify(userRepository, never()).save(any());
    }

    @Test
    void assignUserRole_whenUserNotExist_shouldThrowException() {
        when(userRepository.findUserByIdAndDeletedFalse(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminService.assignUserRole(USER_ID, "ADMIN"))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining(USER_ID);

        verify(keycloakService, never()).assignRole(any(), any());
        verify(eventService, never()).publishRoleChanged(any(), any());
    }

    @Test
    void assignUserRole_whenKeycloakFails_shouldNotPublishEvent() {
        String role = "ADMIN";
        when(userRepository.findUserByIdAndDeletedFalse(USER_ID)).thenReturn(Optional.of(user));

        doThrow(new RuntimeException("Keycloak error"))
                .when(keycloakService)
                .assignRole(KEYCLOAK_ID, role);

        assertThatThrownBy(() -> adminService.assignUserRole(USER_ID, role))
                .isInstanceOf(RuntimeException.class);

        verify(keycloakService).assignRole(user.getKeycloakId(), role);
        verify(eventService, never()).publishRoleChanged(any(), any());
    }

    @Test
    void disableUser_whenUserExist_shouldDisableUserAndPublishEvent() {
        when(userRepository.findUserByIdAndDeletedFalse(USER_ID)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        adminService.disableUser(USER_ID);

        assertThat(user.getDeleted()).isTrue();
        assertThat(user.getUpdatedAt()).isAfter(CREATED_AT);

        verify(keycloakService).disableUser(user.getKeycloakId());
        verify(userRepository).save(user);
        verify(eventService).publishUserDeleted(user);
    }

    @Test
    void disableUser_whenUserNotExist_shouldThrowException() {
        when(userRepository.findUserByIdAndDeletedFalse(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminService.disableUser(USER_ID))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining(USER_ID);

        verify(keycloakService, never()).disableUser(any());
        verify(userRepository, never()).save(any());
        verify(eventService, never()).publishUserDeleted(any());
    }

    @Test
    void deleteUser_whenKeycloakDisableFails_shouldNotSaveOrPublishEvent() {
        when(userRepository.findUserByIdAndDeletedFalse(USER_ID)).thenReturn(Optional.of(user));

        doThrow(new RuntimeException("Keycloak unavailable"))
                .when(keycloakService)
                .disableUser(KEYCLOAK_ID);

        assertThatThrownBy(() -> adminService.disableUser(USER_ID))
                .isInstanceOf(RuntimeException.class);

        verify(keycloakService).disableUser(user.getKeycloakId());
        verify(userRepository, never()).save(any());
        verify(eventService, never()).publishUserDeleted(any());
    }
}