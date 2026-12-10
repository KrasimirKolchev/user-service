package com.krasimirkolchev.userservice.unitTests;

import com.krasimirkolchev.userservice.common.UserTestsCommon;
import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.dto.UpdateUserRequest;
import com.krasimirkolchev.userservice.exception.KeycloakException;
import com.krasimirkolchev.userservice.exception.UserAlreadyExistException;
import com.krasimirkolchev.userservice.exception.UserCreationException;
import com.krasimirkolchev.userservice.service.KeycloakServiceImpl;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.*;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KeycloakServiceImplTest {
    @Mock
    private Keycloak keycloak;
    @Mock
    private RealmResource realmResource;
    @Mock
    private UsersResource usersResource;
    @Mock
    private UserResource userResource;
    @Mock
    private Response response;
    @Mock
    private RoleMappingResource roleMappingResource;
    @Mock
    private RoleScopeResource roleScopeResource;
    @Mock
    private RolesResource rolesResource;
    @Mock
    private RoleResource roleResource;
    @InjectMocks
    KeycloakServiceImpl keycloakService;
    private static final String REALM = "fintech";
    private static final String KEYCLOAK_ID = "kc-user-id";
    private static final String ROLE = "ADMIN";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(keycloakService, "realmName", REALM);
    }

    @Test
    void createUser_whenSuccessful_shouldCreateUserAndAssignDefaultRole() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();
        RoleRepresentation role = new RoleRepresentation();
        role.setName("USER");

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.create(any(UserRepresentation.class))).thenReturn(response);
        when(response.getStatus()).thenReturn(Response.Status.CREATED.getStatusCode());
        when(response.getHeaderString("Location")).thenReturn("http://localhost/users/" + KEYCLOAK_ID);
        when(usersResource.get(KEYCLOAK_ID)).thenReturn(userResource);
        when(userResource.roles()).thenReturn(roleMappingResource);
        when(realmResource.roles()).thenReturn(rolesResource);
        when(rolesResource.get("USER")).thenReturn(roleResource);
        when(roleResource.toRepresentation()).thenReturn(role);
        when(roleMappingResource.realmLevel()).thenReturn(roleScopeResource);

        String result = keycloakService.createUser(request);

        assertThat(result).isEqualTo(KEYCLOAK_ID);

        verify(usersResource).create(any(UserRepresentation.class));
        verify(userResource).resetPassword(any(CredentialRepresentation.class));
        verify(roleScopeResource).add(List.of(role));
    }

    @Test
    void createUser_whenKeycloakReturnsConflict_shouldThrowException() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.create(any(UserRepresentation.class)))
                .thenThrow(new UserAlreadyExistException("Already exists"));

        assertThatThrownBy(() -> keycloakService.createUser(request))
                .isInstanceOf(UserCreationException.class)
                .hasMessage("Failed to create user")
                .hasCauseInstanceOf(UserAlreadyExistException.class);

        verify(userResource, never()).resetPassword(any());
    }

    @Test
    void createUser_whenKeycloakReturnsInvalidStatus_shouldThrowException() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.create(any(UserRepresentation.class))).thenReturn(response);
        when(response.getStatus()).thenReturn(Response.Status.BAD_REQUEST.getStatusCode());

        assertThatThrownBy(() -> keycloakService.createUser(request))
                .isInstanceOf(UserCreationException.class)
                .hasMessage("Failed to create user");

        verify(userResource, never()).resetPassword(any());
    }

    @Test
    void createUser_whenLocationHeaderMissing_shouldThrowException() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.create(any(UserRepresentation.class))).thenReturn(response);
        when(response.getStatus()).thenReturn(Response.Status.CREATED.getStatusCode());
        when(response.getHeaderString("Location")).thenReturn(null);

        assertThatThrownBy(() -> keycloakService.createUser(request))
                .isInstanceOf(UserCreationException.class)
                .hasMessage("Failed to create user");
    }

    @Test
    void createUser_whenPasswordFails_shouldRollbackCreatedUser() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.create(any(UserRepresentation.class))).thenReturn(response);
        when(response.getStatus()).thenReturn(Response.Status.CREATED.getStatusCode());
        when(response.getHeaderString("Location")).thenReturn("http://localhost/users/" + KEYCLOAK_ID);
        when(usersResource.get(KEYCLOAK_ID)).thenReturn(userResource);

        doThrow(new RuntimeException("Password failure"))
                .when(userResource)
                .resetPassword(any());

        assertThatThrownBy(() -> keycloakService.createUser(request))
                .isInstanceOf(UserCreationException.class);

        verify(usersResource).delete(KEYCLOAK_ID);
    }

    @Test
    void createUser_whenRoleAssignmentFails_shouldRollbackUser() {
        CreateUserRequest request = UserTestsCommon.createUserRequest();

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.create(any(UserRepresentation.class))).thenReturn(response);
        when(response.getStatus()).thenReturn(Response.Status.CREATED.getStatusCode());
        when(response.getHeaderString("Location")).thenReturn("http://localhost/users/" + KEYCLOAK_ID);
        when(usersResource.get(KEYCLOAK_ID)).thenReturn(userResource);
        when(realmResource.roles()).thenReturn(rolesResource);
        when(rolesResource.get("USER")).thenThrow(new RuntimeException("Role not found"));

        assertThatThrownBy(() -> keycloakService.createUser(request))
                .isInstanceOf(UserCreationException.class)
                .hasMessage("Failed to create user");

        verify(usersResource).delete(KEYCLOAK_ID);
    }

    @Test
    void updateUser_whenSuccessful_shouldUpdateRepresentation() {
        UpdateUserRequest request = new UpdateUserRequest(
                "UpdatedJohn",
                "UpdatedDoe",
                "updated@test.com"
        );

        UserRepresentation representation = new UserRepresentation();
        representation.setFirstName("John");
        representation.setLastName("Doe");
        representation.setEmail("old@test.com");

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(KEYCLOAK_ID)).thenReturn(userResource);
        when(userResource.toRepresentation()).thenReturn(representation);

        keycloakService.updateUser(KEYCLOAK_ID, request);

        assertThat(representation.getFirstName()).isEqualTo("UpdatedJohn");
        assertThat(representation.getLastName()).isEqualTo("UpdatedDoe");
        assertThat(representation.getEmail()).isEqualTo("updated@test.com");

        verify(userResource).update(representation);
    }

    @Test
    void updateUser_whenOnlyEmailProvided_shouldUpdateEmailOnly() {
        UpdateUserRequest request = new UpdateUserRequest(null, null, "updated@test.com");

        UserRepresentation representation = new UserRepresentation();
        representation.setFirstName("John");
        representation.setLastName("Doe");
        representation.setEmail("old@test.com");

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(KEYCLOAK_ID)).thenReturn(userResource);
        when(userResource.toRepresentation()).thenReturn(representation);

        keycloakService.updateUser(KEYCLOAK_ID, request);

        assertThat(representation.getFirstName()).isEqualTo("John");
        assertThat(representation.getLastName()).isEqualTo("Doe");
        assertThat(representation.getEmail()).isEqualTo("updated@test.com");

        verify(userResource).update(representation);
    }

    @Test
    void updateUser_whenKeycloakFails_shouldThrowKeycloakException() {
        UpdateUserRequest request = new UpdateUserRequest("John", "Doe", "test@test.com");

        when(keycloak.realm(REALM)).thenThrow(new RuntimeException("Keycloak unavailable"));

        assertThatThrownBy(() -> keycloakService.updateUser(KEYCLOAK_ID, request))
                .isInstanceOf(KeycloakException.class)
                .hasMessage("Unable to update Keycloak user");
    }

    @Test
    void deleteUser_whenSuccessful_shouldDeleteUser() {
        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.delete(KEYCLOAK_ID)).thenReturn(response);
        when(response.getStatus()).thenReturn(Response.Status.NO_CONTENT.getStatusCode());

        keycloakService.deleteUser(KEYCLOAK_ID);

        verify(usersResource).delete(KEYCLOAK_ID);
        verify(response).getStatus();
    }

    @Test
    void deleteUser_whenKeycloakDeleteFails_shouldThrowException() {
        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.delete(KEYCLOAK_ID)).thenReturn(response);
        when(response.getStatus()).thenReturn(Response.Status.BAD_REQUEST.getStatusCode());

        assertThatThrownBy(() -> keycloakService.deleteUser(KEYCLOAK_ID))
                .isInstanceOf(KeycloakException.class)
                .hasMessage("Unable to delete Keycloak user");

        verify(usersResource).delete(KEYCLOAK_ID);
    }

    @Test
    void deleteUser_whenKeycloakThrowsException_shouldPropagateException() {
        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.delete(KEYCLOAK_ID)).thenThrow(new RuntimeException("Keycloak unavailable"));

        assertThatThrownBy(() -> keycloakService.deleteUser(KEYCLOAK_ID))
                .isInstanceOf(KeycloakException.class)
                .hasMessage("Unable to delete Keycloak user");
    }

    @Test
    void assignRole_whenRoleAlreadyAssigned_shouldNotAddAgain() {
        RoleRepresentation role = new RoleRepresentation();
        role.setName(ROLE);

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(KEYCLOAK_ID)).thenReturn(userResource);
        when(realmResource.roles()).thenReturn(rolesResource);
        when(rolesResource.get(ROLE)).thenReturn(roleResource);
        when(roleResource.toRepresentation()).thenReturn(role);
        when(userResource.roles()).thenReturn(roleMappingResource);
        when(roleMappingResource.realmLevel()).thenReturn(roleScopeResource);
        when(roleScopeResource.listAll()).thenReturn(List.of(role));

        keycloakService.assignRole(KEYCLOAK_ID, ROLE);

        verify(roleScopeResource, never()).add(anyList());
    }

    @Test
    void assignRole_whenRoleMissing_shouldAssignRole() {
        RoleRepresentation role = new RoleRepresentation();
        role.setName(ROLE);

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(KEYCLOAK_ID)).thenReturn(userResource);
        when(realmResource.roles()).thenReturn(rolesResource);
        when(rolesResource.get(ROLE)).thenReturn(roleResource);
        when(roleResource.toRepresentation()).thenReturn(role);
        when(userResource.roles()).thenReturn(roleMappingResource);
        when(roleMappingResource.realmLevel()).thenReturn(roleScopeResource);
        when(roleScopeResource.listAll()).thenReturn(List.of());

        keycloakService.assignRole(KEYCLOAK_ID, ROLE);

        verify(roleScopeResource).add(List.of(role));
    }

    @Test
    void disableUser_shouldSetEnabledFalse() {
        UserRepresentation representation = new UserRepresentation();
        representation.setEnabled(true);

        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(KEYCLOAK_ID)).thenReturn(userResource);
        when(userResource.toRepresentation()).thenReturn(representation);

        keycloakService.disableUser(KEYCLOAK_ID);

        assertThat(representation.isEnabled()).isFalse();
        verify(userResource).update(representation);
    }

    @Test
    void disableUser_whenKeycloakCannotLoadUser_shouldThrowException() {
        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(KEYCLOAK_ID)).thenReturn(userResource);
        when(userResource.toRepresentation()).thenThrow(new RuntimeException("Keycloak unavailable"));

        assertThatThrownBy(() -> keycloakService.disableUser(KEYCLOAK_ID))
                .isInstanceOf(KeycloakException.class)
                .hasMessageContaining(KEYCLOAK_ID);

        verify(userResource, never()).update(any());
    }

    @Test
    void disableUser_whenUpdateFails_shouldThrowException() {
        UserRepresentation representation = new UserRepresentation();
        representation.setEnabled(true);
        when(keycloak.realm(REALM)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(KEYCLOAK_ID)).thenReturn(userResource);
        when(userResource.toRepresentation()).thenReturn(representation);

        doThrow(new RuntimeException("Keycloak unavailable"))
                .when(userResource)
                .update(representation);

        assertThatThrownBy(() -> keycloakService.disableUser(KEYCLOAK_ID))
                .isInstanceOf(KeycloakException.class)
                .hasMessageContaining(KEYCLOAK_ID);

        assertThat(representation.isEnabled()).isFalse();
    }
}