package com.krasimirkolchev.userservice.messaging;

import com.krasimirkolchev.apicommon.enums.UserEventType;
import com.krasimirkolchev.apicommon.event.UserEvent;
import com.krasimirkolchev.userservice.persistence.User;
import com.krasimirkolchev.userservice.service.UserEventOutboxService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
public class UserEventProducer implements EventService {
    private final UserEventOutboxService outboxService;

    @Autowired
    public UserEventProducer(UserEventOutboxService outboxService) {
        this.outboxService = outboxService;
    }

    @Override
    public void publishUserCreated(User user) {
        UserEvent event = new UserEvent(
                UUID.randomUUID().toString(),
                UserEventType.CREATED,
                user.getId(),
                user.getKeycloakId(),
                user.getUsername(),
                user.getEmail(),
                null,
                user.getCreatedAt());
        outboxService.save(user.getId(), UserEventType.CREATED.name(), event);
    }

    @Override
    public void publishRoleChanged(User user, String role) {
        UserEvent event = new UserEvent(
                UUID.randomUUID().toString(),
                UserEventType.ROLE_CHANGED,
                user.getId(),
                null,
                null,
                null,
                role,
                Instant.now());
        outboxService.save(user.getId(), UserEventType.ROLE_CHANGED.name(), event);
    }

    @Override
    public void publishUserDeleted(User user) {
        UserEvent event = new UserEvent(
                UUID.randomUUID().toString(),
                UserEventType.DELETED,
                user.getId(),
                user.getKeycloakId(),
                null,
                null,
                null,
                Instant.now());
        outboxService.save(user.getId(), UserEventType.DELETED.name(), event);
    }
}
