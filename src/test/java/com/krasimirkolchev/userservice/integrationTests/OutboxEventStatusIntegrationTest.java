package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.apicommon.enums.UserEventType;
import com.krasimirkolchev.apicommon.event.UserEvent;
import com.krasimirkolchev.userservice.messaging.OutboxEventStatusService;
import com.krasimirkolchev.userservice.persistence.OutboxEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.*;
import static org.assertj.core.api.Assertions.assertThat;

@TestPropertySource(properties = {"outbox.publisher.max-attempts=3"})
class OutboxEventStatusIntegrationTest extends BaseIntegrationTest {
    @Autowired
    private OutboxEventStatusService statusService;

    @Test
    @Transactional
    void shouldIncrementRetryCountAndMakeEventAvailableAgain() {
        OutboxEvent event = createEvent();
        event.setProcessing(true);

        OutboxEvent saved = outboxEventRepository.saveAndFlush(event);

        statusService.resetProcessing(saved);

        OutboxEvent current = outboxEventRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(current.isProcessing()).isFalse();
        assertThat(current.getRetryCount()).isEqualTo(1);
        assertThat(current.isFailed()).isFalse();

        assertThat(outboxEventRepository
                .findTop100ByPublishedFalseAndFailedFalseAndProcessingFalseOrderByCreatedAtAsc())
                .extracting(OutboxEvent::getId)
                .contains(saved.getId());
    }

    @Test
    @Transactional
    void shouldMarkEventAsFailedAfterMaximumAttempts() {
        OutboxEvent event = createEvent();
        event.setProcessing(true);
        event.setRetryCount(2);

        OutboxEvent saved = outboxEventRepository.saveAndFlush(event);

        statusService.resetProcessing(saved);

        OutboxEvent current = outboxEventRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(current.getRetryCount()).isEqualTo(3);
        assertThat(current.isProcessing()).isFalse();
        assertThat(current.isFailed()).isTrue();
        assertThat(current.getFailureReason()).contains("Maximum user outbox publishing attempts exceeded");

        assertThat(outboxEventRepository
                .findTop100ByPublishedFalseAndFailedFalseAndProcessingFalseOrderByCreatedAtAsc())
                .extracting(OutboxEvent::getId)
                .doesNotContain(saved.getId());
    }

    @Test
    void shouldMarkEventAsPublished() {
        OutboxEvent event = createEvent();
        event.setProcessing(true);

        OutboxEvent saved = outboxEventRepository.saveAndFlush(event);

        statusService.markPublished(saved);

        OutboxEvent current = outboxEventRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(current.isPublished()).isTrue();
        assertThat(current.isProcessing()).isFalse();
        assertThat(current.getPublishedAt()).isNotNull();
        assertThat(current.getRetryCount()).isZero();
        assertThat(current.isFailed()).isFalse();
    }

    private OutboxEvent createEvent() {
        try {
            UserEvent created = new UserEvent(
                    UUID.randomUUID().toString(),
                    UserEventType.CREATED,
                    UUID.randomUUID().toString(),
                    UUID.randomUUID().toString(),
                    USERNAME + getRandom(),
                    USERNAME + getRandom() + EMAIL,
                    null,
                    Instant.now()
            );
            OutboxEvent event = new OutboxEvent(
                    created.userId(),
                    UserEventType.CREATED.name(),
                    objectMapper.writeValueAsString(created));

            return outboxEventRepository.saveAndFlush(event);
        } catch (Exception ex) {
            throw new RuntimeException("Unable to create test outbox event", ex);
        }
    }
}
