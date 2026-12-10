package com.krasimirkolchev.userservice.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, String> {

    Optional<User> findUserByKeycloakIdAndDeletedFalse(String keycloakId);

    Optional<User> findUserByIdAndDeletedFalse(String id);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);
}
