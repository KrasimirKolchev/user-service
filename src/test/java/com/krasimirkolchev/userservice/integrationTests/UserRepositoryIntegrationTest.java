package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.userservice.persistence.User;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.*;
import static org.assertj.core.api.Assertions.assertThat;

class UserRepositoryIntegrationTest extends BaseIntegrationTest {

    @Test
    void save_shouldPersistUser() {
        User user = createUser(false);

        User entity = userRepository.saveAndFlush(user);

        assertThat(entity.getId()).isNotBlank();
        assertThat(entity.getKeycloakId()).isEqualTo(KEYCLOAK_ID);
        assertThat(entity.getUsername()).isEqualTo(USERNAME);
        assertThat(entity.getEmail()).isEqualTo(EMAIL);
        assertThat(entity.getFirstName()).isEqualTo(FIRST_NAME);
        assertThat(entity.getLastName()).isEqualTo(LAST_NAME);
        assertThat(entity.getCreatedAt()).isEqualTo(CREATED_AT);
        assertThat(entity.getDeleted()).isEqualTo(false);
    }

    @Test
    void findUserByKeycloakIdAndDeletedFalse_WhenUserNotDeleted_shouldReturnUser() {
        User user = createUser(false);

        userRepository.saveAndFlush(user);
        Optional<User> optionalEntity = userRepository.findUserByKeycloakIdAndDeletedFalse(KEYCLOAK_ID);

        assertThat(optionalEntity.isPresent()).isTrue();
        User saved = optionalEntity.get();
        assertThat(saved.getKeycloakId()).isEqualTo(KEYCLOAK_ID);
    }

    @Test
    void findUserByKeycloakIdAndDeletedFalse_WhenUserDeleted_shouldReturnUser() {
        User user = createUser(false);
        user.setDeleted(true);
        userRepository.saveAndFlush(user);
        Optional<User> optionalEntity = userRepository.findUserByKeycloakIdAndDeletedFalse(KEYCLOAK_ID);

        assertThat(optionalEntity.isPresent()).isFalse();
    }

    @Test
    void findUserByIdAndDeletedFalse_WhenUserNotDeleted_shouldReturnUser() {
        User user = createUser(false);

        User saved = userRepository.saveAndFlush(user);
        Optional<User> result = userRepository.findUserByIdAndDeletedFalse(saved.getId());

        assertThat(result.isPresent()).isTrue();
        assertThat(result.get().getId()).isEqualTo(saved.getId());
    }

    @Test
    void findUserByIdAndDeletedFalse_WhenUserDeleted_shouldReturnUser() {
        User user = createUser(false);

        User saved = userRepository.saveAndFlush(user);
        Optional<User> result = userRepository.findUserByIdAndDeletedFalse(saved.getId());

        assertThat(result.isPresent()).isTrue();
    }

    @Test
    void existsByUsername_whenUserExist_returnTrue() {
        User user = createUser(false);

        userRepository.saveAndFlush(user);

        assertThat(userRepository.existsByUsername(USERNAME)).isTrue();
    }

    @Test
    void existsByUsername_whenUserNotExist_returnFalse() {
        User user = createUser(false);

        userRepository.saveAndFlush(user);

        assertThat(userRepository.existsByUsername("asd")).isFalse();
    }

    @Test
    void existsByEmail_whenEmailExist_returnTrue() {
        User user = createUser(false);

        userRepository.saveAndFlush(user);

        assertThat(userRepository.existsByEmail(EMAIL)).isTrue();
    }
}