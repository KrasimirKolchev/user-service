package com.krasimirkolchev.userservice.service;

import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.dto.UpdateUserRequest;
import com.krasimirkolchev.userservice.dto.UserResponse;
import com.krasimirkolchev.userservice.exception.UserAlreadyExistException;
import com.krasimirkolchev.userservice.exception.UserNotFoundException;
import com.krasimirkolchev.userservice.mapper.UserMapper;
import com.krasimirkolchev.userservice.messaging.EventService;
import com.krasimirkolchev.userservice.persistence.User;
import com.krasimirkolchev.userservice.persistence.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final KeycloakService keycloakService;
    private final EventService eventService;

    @Autowired
    public UserServiceImpl(
            UserRepository userRepository,
            UserMapper userMapper,
            KeycloakService keycloakService,
            EventService eventService) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.keycloakService = keycloakService;
        this.eventService = eventService;
    }

    @Override
    public UserResponse getUserByKeycloakId(String keycloakId) {
        User user = userRepository.findUserByKeycloakIdAndDeletedFalse(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(
                        String.format("User with keycloakId %s not found!", keycloakId)));

        return userMapper.toResponse(user);
    }

    @Override
    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new UserAlreadyExistException("User with username:" + request.username() + " already exists");
        }

        if (userRepository.existsByEmail(request.email())) {
            throw new UserAlreadyExistException("User with email:" + request.email() + " already exists");
        }

        String keycloakId = keycloakService.createUser(request);

        try {
            User user = new User(
                    keycloakId,
                    request.username(),
                    request.email(),
                    request.firstName(),
                    request.lastName(),
                    Instant.now(),
                    Instant.now());

            User created = userRepository.saveAndFlush(user);

            log.info("Created user with id:{} username:{}, firstName:{}, lastName:{}, email:{}, keycloakId:{}",
                    created.getId(),
                    created.getUsername(),
                    created.getFirstName(),
                    created.getLastName(),
                    created.getEmail(),
                    created.getKeycloakId());

            eventService.publishUserCreated(created);

            return userMapper.toResponse(created);

        } catch (Exception ex) {
            try {
                keycloakService.deleteUser(keycloakId);
                log.info("deleting keycloak user after failed db creation with keycloakId:{}", keycloakId);
            } catch (Exception deleteEx) {
                ex.addSuppressed(deleteEx);
            }

            throw new RuntimeException("Failed to create user", ex);
        }
    }

    @Override
    @Transactional
    public UserResponse updateUser(String keycloakId, UpdateUserRequest request) {
        User old = userRepository.findUserByKeycloakIdAndDeletedFalse(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(
                        String.format("User with keycloakId:%s not found!", keycloakId)));

        User updated = userRepository.save(updateUser(old, request));
        keycloakService.updateUser(keycloakId, request);
        log.info("Update user with id:{}, keycloakId:{}",
                old.getId(),
                old.getKeycloakId());

        return userMapper.toResponse(updated);
    }

    private User updateUser(User old, UpdateUserRequest request) {
        if (request.firstName() != null && !request.firstName().isEmpty()) {
            old.setFirstName(request.firstName());
        }

        if (request.lastName() != null && !request.lastName().isEmpty()) {
            old.setLastName(request.lastName());
        }

        if (request.email() != null && !request.email().isEmpty()) {
            if (userRepository.existsByEmail(request.email())) {
                throw new UserAlreadyExistException("User with email:" + request.email() + " already exists");
            }
            old.setEmail(request.email());
        }

        old.setUpdatedAt(Instant.now());

        return old;
    }
}