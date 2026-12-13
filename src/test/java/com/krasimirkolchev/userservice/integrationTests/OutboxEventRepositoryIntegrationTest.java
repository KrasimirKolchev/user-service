package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.userservice.persistence.OutboxEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxEventRepositoryIntegrationTest extends BaseIntegrationTest {

    @Test
    void save_shouldPersistOutboxEvent() {
        OutboxEvent event = new OutboxEvent(
                "user-id",
                "UserCreated",
                "{\"username\":\"testUser\"}"
        );

        OutboxEvent saved = outboxEventRepository.save(event);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getAggregateId()).isEqualTo("user-id");
        assertThat(saved.getEventType()).isEqualTo("UserCreated");
        assertThat(saved.isPublished()).isFalse();
        assertThat(saved.isProcessing()).isFalse();
        assertThat(saved.getRetryCount()).isZero();
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void findById_whenEventExists_shouldReturnEvent() {
        OutboxEvent event = new OutboxEvent(
                "user-id",
                "UserCreated",
                "{}"
        );

        OutboxEvent saved = outboxEventRepository.save(event);

        Optional<OutboxEvent> result = outboxEventRepository.findById(saved.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getEventType()).isEqualTo("UserCreated");
    }


    @Test
    void save_shouldStorePublishedState() {
        OutboxEvent event = new OutboxEvent(
                "user-id",
                "UserDeleted",
                "{}"
        );

        event.setPublished(true);
        event.setPublishedAt(Instant.now());

        OutboxEvent saved = outboxEventRepository.save(event);
        OutboxEvent result = outboxEventRepository.findById(saved.getId()).orElseThrow();

        assertThat(result.isPublished()).isTrue();
        assertThat(result.getPublishedAt()).isNotNull();
    }
}