package com.krasimirkolchev.userservice.service;

import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.dto.UpdateUserRequest;
import com.krasimirkolchev.userservice.exception.KeycloakException;
import com.krasimirkolchev.userservice.exception.UserAlreadyExistException;
import com.krasimirkolchev.userservice.exception.UserCreationException;
import jakarta.ws.rs.core.Response;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class KeycloakServiceImpl implements KeycloakService {
    private static final String DEFAULT_ROLE = "USER";
    @Value("${keycloak.realm}")
    private String realmName;
    private final Keycloak keycloak;

    @Autowired
    public KeycloakServiceImpl(Keycloak keycloak) {
        this.keycloak = keycloak;
    }

    @Override
    public String createUser(CreateUserRequest request) {
        UserRepresentation user = buildUserRepresentation(request);
        String keycloakId = null;
        RealmResource realm = null;
        try {
            realm = keycloak.realm(realmName);
            keycloakId = createKeycloakUser(realm, user);
            UserResource userResource = realm.users().get(keycloakId);
            setUserPassword(userResource, request.password());
            setRealmRole(realm, userResource, DEFAULT_ROLE);

            log.info("Successfully created Keycloak user username:{}, keycloakId:{}",
                    request.username(),
                    keycloakId);
            return keycloakId;
        } catch (UserAlreadyExistException e) {
            log.error("Failed creating Keycloak user username:{} already exist", request.username(), e);
            throw new UserCreationException("Failed to create user", e);
        } catch (Exception ex) {
            log.error("Failed creating Keycloak user username:{}", request.username(), ex);

            if (keycloakId != null) {
                rollbackUserCreation(realm, keycloakId);
                log.info("Rolled back Keycloak user creation keycloakId:{}", keycloakId);
            }

            throw new UserCreationException("Failed to create user", ex);
        }
    }

    @Override
    public void updateUser(String keycloakId, UpdateUserRequest request) {
        try {
            RealmResource realmResource = keycloak.realm(realmName);
            UserResource userResource = realmResource.users().get(keycloakId);
            UserRepresentation userRepresentation = userResource.toRepresentation();

            if (request.firstName() != null && !request.firstName().isEmpty()) {
                userRepresentation.setFirstName(request.firstName());
            }

            if (request.lastName() != null && !request.lastName().isEmpty()) {
                userRepresentation.setLastName(request.lastName());
            }

            if (request.email() != null && !request.email().isEmpty()) {
                userRepresentation.setEmail(request.email());
            }

            userResource.update(userRepresentation);
            log.info("Successfully updated Keycloak user keycloakId:{}", keycloakId);
        } catch (Exception ex) {
            log.error("Failed updating Keycloak user keycloakId:{}", keycloakId, ex);
            throw new KeycloakException("Unable to update Keycloak user", ex);
        }
    }

    @Override
    public void deleteUser(String keycloakId) {
        try (Response response = keycloak.realm(realmName)
                .users()
                .delete(keycloakId)) {

            if (response.getStatus() != Response.Status.NO_CONTENT.getStatusCode()) {
                throw new KeycloakException("Failed to delete Keycloak user. Status: " + response.getStatus());
            }

            log.info("Deleted Keycloak user:{}", keycloakId);
        } catch (Exception ex) {
            log.error("Failed deleting Keycloak user:{}", keycloakId, ex);
            throw new KeycloakException("Unable to delete Keycloak user", ex);
        }
    }

    @Override
    public void assignRole(String keycloakId, String role) {
        try {
            RealmResource realm = keycloak.realm(realmName);
            UserResource userResource = realm.users().get(keycloakId);
            RoleRepresentation roleResource = realm.roles().get(role).toRepresentation();
            boolean alreadyAssigned = userResource.roles()
                    .realmLevel()
                    .listAll()
                    .stream()
                    .anyMatch(r -> r.getName().equals(role));

            if (alreadyAssigned) {
                log.info("Role:{} already assigned to user with keycloak id:{}", role, keycloakId);
                return;
            }
            userResource.roles().realmLevel().add(List.of(roleResource));
        } catch (Exception ex) {
            log.error("Failed assigning role:{} to Keycloak user:{}", role, keycloakId, ex);

            throw new KeycloakException("Unable to assign role", ex);
        }
    }

    @Override
    public void disableUser(String keycloakId) {
        try {
            RealmResource realm = keycloak.realm(realmName);
            UserResource user = realm.users().get(keycloakId);
            UserRepresentation representation = user.toRepresentation();
            representation.setEnabled(false);
            user.update(representation);

            log.info("Disabled Keycloak user:{}", keycloakId);
        } catch (Exception ex) {
            log.error("Failed to disable Keycloak user:{}", keycloakId, ex);
            throw new KeycloakException("Unable to disable Keycloak user: " + keycloakId, ex);
        }
    }

    private static UserRepresentation buildUserRepresentation(CreateUserRequest request) {
        UserRepresentation user = new UserRepresentation();
        user.setEnabled(true);
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        return user;
    }

    private static String createKeycloakUser(RealmResource realm, UserRepresentation user) {
        String location;
        try (Response response = realm.users().create(user)) {
            if (response.getStatus() == Response.Status.CONFLICT.getStatusCode()) {
                throw new UserAlreadyExistException("User already exist with username: " + user.getUsername());
            }

            if (response.getStatus() != Response.Status.CREATED.getStatusCode()) {
                throw new KeycloakException("Failed to create Keycloak user with username: " + user.getUsername());
            }

            location = response.getHeaderString("Location");

            if (location == null || location.isBlank()) {
                throw new KeycloakException("Missing Keycloak location header");
            }
        }

        return location.substring(location.lastIndexOf("/") + 1);
    }

    private void setUserPassword(UserResource userResource, String password) {
        CredentialRepresentation credential = new CredentialRepresentation();
        credential.setType(CredentialRepresentation.PASSWORD);
        credential.setValue(password);
        credential.setTemporary(false);
        userResource.resetPassword(credential);
    }

    private void setRealmRole(RealmResource realm, UserResource userResource, String defaultRole) {
        RoleRepresentation role =
                realm.roles()
                        .get(defaultRole)
                        .toRepresentation();

        userResource
                .roles()
                .realmLevel()
                .add(List.of(role));
    }

    private void rollbackUserCreation(RealmResource realm, String keycloakId) {
        try {
            realm.users().delete(keycloakId);

        } catch (Exception ignored) {

            // optional logging
        }
    }
}