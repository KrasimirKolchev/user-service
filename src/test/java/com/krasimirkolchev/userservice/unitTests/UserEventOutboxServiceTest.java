package com.krasimirkolchev.userservice.unitTests;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krasimirkolchev.userservice.persistence.OutboxEvent;
import com.krasimirkolchev.userservice.persistence.OutboxEventRepository;
import com.krasimirkolchev.userservice.service.UserEventOutboxService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserEventOutboxServiceTest {
    @Mock
    private OutboxEventRepository outboxRepository;
    @Mock
    private ObjectMapper objectMapper;
    @InjectMocks
    private UserEventOutboxService outboxService;


    @Test
    void save_shouldCreateAndPersistOutboxEvent() throws JsonProcessingException {
        String aggregateId = "user-id";
        String eventType = "UserCreated";
        Object event = new Object();

        when(objectMapper.writeValueAsString(event)).thenReturn("{\"name\":\"test\"}");

        outboxService.save(aggregateId, eventType, event);
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);

        verify(outboxRepository).saveAndFlush(captor.capture());

        OutboxEvent saved = captor.getValue();

        assertThat(saved.getAggregateId()).isEqualTo(aggregateId);
        assertThat(saved.getEventType()).isEqualTo(eventType);
        assertThat(saved.getPayload()).isEqualTo("{\"name\":\"test\"}");
        assertThat(saved.isPublished()).isFalse();
        assertThat(saved.isProcessing()).isFalse();
        assertThat(saved.getRetryCount()).isZero();
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void save_whenSerializationFails_shouldThrowRuntimeException() throws JsonProcessingException {
        Object event = new Object();

        when(objectMapper.writeValueAsString(event))
                .thenThrow(new JsonProcessingException("serialization failed") {});

        assertThatThrownBy(() -> outboxService.save("user-id", "UserCreated", event))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Unable to create user outbox event");

        verify(outboxRepository, never()).save(any());
    }

    @Test
    void save_whenRepositoryFails_shouldThrowRuntimeException() throws Exception {
        Object event = new Object();

        when(objectMapper.writeValueAsString(event)).thenReturn("{\"name\":\"test\"}");

        doThrow(new RuntimeException("database error"))
                .when(outboxRepository)
                .saveAndFlush(any(OutboxEvent.class));

        assertThatThrownBy(() -> outboxService.save("user-id", "UserCreated", event))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Unable to create user outbox event");

        verify(outboxRepository).saveAndFlush(any(OutboxEvent.class));
    }
}