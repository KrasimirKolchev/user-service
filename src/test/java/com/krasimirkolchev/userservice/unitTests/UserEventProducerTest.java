package com.krasimirkolchev.userservice.unitTests;

import com.krasimirkolchev.apicommon.enums.UserEventType;
import com.krasimirkolchev.apicommon.event.UserEvent;
import com.krasimirkolchev.userservice.common.UserTestsCommon;
import com.krasimirkolchev.userservice.messaging.UserEventProducer;
import com.krasimirkolchev.userservice.persistence.User;
import com.krasimirkolchev.userservice.service.UserEventOutboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UserEventProducerTest {
    @Mock
    private UserEventOutboxService outboxService;
    private UserEventProducer eventProducer;
    private User user;

    @BeforeEach
    void setUp() {
        eventProducer = new UserEventProducer(outboxService);
        user = UserTestsCommon.createUser(true);
    }

    @Test
    void publishUserCreated_shouldCreateOutboxEvent() {
        eventProducer.publishUserCreated(user);

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);

        verify(outboxService).save(
                eq(USER_ID),
                eq(UserEventType.CREATED.name()),
                eventCaptor.capture()
        );

        assertThat(eventCaptor.getValue()).isInstanceOf(UserEvent.class);
    }

    @Test
    void publishRoleChanged_shouldCreateOutboxEvent() {
        String role = "ADMIN";

        eventProducer.publishRoleChanged(user, role);

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);

        verify(outboxService).save(
                eq(USER_ID),
                eq(UserEventType.ROLE_CHANGED.name()),
                eventCaptor.capture()
        );

        assertThat(eventCaptor.getValue()).isInstanceOf(UserEvent.class);
        UserEvent event = (UserEvent) eventCaptor.getValue();
        assertThat(event.role()).isEqualTo(role);
        assertThat(event.userId()).isEqualTo(USER_ID);
    }

    @Test
    void publishUserDeleted_shouldCreateOutboxEvent() {
        eventProducer.publishUserDeleted(user);

        ArgumentCaptor<UserEvent> eventCaptor = ArgumentCaptor.forClass(UserEvent.class);

        verify(outboxService).save(
                eq(USER_ID),
                eq(UserEventType.DELETED.name()),
                eventCaptor.capture()
        );

        assertThat(eventCaptor.getValue()).isInstanceOf(UserEvent.class);
        UserEvent event = eventCaptor.getValue();
        assertThat(event.userId()).isEqualTo(USER_ID);
    }

    @Test
    void publishUserCreated_shouldGenerateEventId() {
        eventProducer.publishUserCreated(user);

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);

        verify(outboxService).save(
                eq(USER_ID),
                eq(UserEventType.CREATED.name()),
                eventCaptor.capture()
        );

        UserEvent event = (UserEvent) eventCaptor.getValue();
        assertThat(event.eventId()).isNotBlank();
    }
}