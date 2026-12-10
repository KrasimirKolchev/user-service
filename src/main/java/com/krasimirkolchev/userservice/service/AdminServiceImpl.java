package com.krasimirkolchev.userservice.service;

import com.krasimirkolchev.userservice.dto.UserResponse;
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
public class AdminServiceImpl implements AdminService {
    private final UserRepository userRepository;
    private final KeycloakService keycloakService;
    private final EventService eventService;
    private final UserMapper userMapper;

    @Autowired
    public AdminServiceImpl(
            UserRepository userRepository,
            KeycloakService keycloakService,
            EventService eventService,
            UserMapper userMapper) {
        this.userRepository = userRepository;
        this.keycloakService = keycloakService;
        this.eventService = eventService;
        this.userMapper = userMapper;
    }


    @Override
    @Transactional
    public void assignUserRole(String userId, String role) {
        User user = userRepository.findUserByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new UserNotFoundException(
                        String.format("User with userId:%s not found!", userId)));

        keycloakService.assignRole(user.getKeycloakId(), role);
        eventService.publishRoleChanged(user, role);
        log.info("Assign Role:{} to user with id:{}", role, userId);
    }

    @Override
    @Transactional
    public void disableUser(String userId) {
        User user = userRepository.findUserByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new UserNotFoundException(
                        String.format("User with userId:%s not found!", userId)));

        keycloakService.disableUser(user.getKeycloakId());
        user.setDeleted(true);
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
        eventService.publishUserDeleted(user);
        log.info("Disabled user with id:{}, keycloakId:{}", userId, user.getKeycloakId());
    }

    @Override
    @Transactional
    public List<UserResponse> getUsers() {
        List<User> users = userRepository.findAll();

        return users.stream().map(userMapper::toResponse).toList();
    }

}
