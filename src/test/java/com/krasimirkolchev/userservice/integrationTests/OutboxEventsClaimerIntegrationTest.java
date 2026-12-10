package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.apicommon.enums.UserEventType;
import com.krasimirkolchev.apicommon.event.UserEvent;
import com.krasimirkolchev.userservice.messaging.OutboxEventsClaimer;
import com.krasimirkolchev.userservice.persistence.OutboxEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.*;
import static org.assertj.core.api.Assertions.assertThat;

class OutboxEventsClaimerIntegrationTest extends BaseIntegrationTest {
    @Autowired
    private OutboxEventsClaimer outboxEventsClaimer;

    @Test
    void claimEvents_shouldClaimOnlyPendingEvents() {
        OutboxEvent pending = createUserCreatedOutboxEvent();

        OutboxEvent published = createUserCreatedOutboxEvent();
        published.setPublished(true);

        OutboxEvent processing = createUserCreatedOutboxEvent();
        processing.setProcessing(true);

        OutboxEvent failed = createUserCreatedOutboxEvent();
        failed.setFailed(true);

        outboxEventRepository.saveAllAndFlush(List.of(pending, published, processing, failed));

        List<OutboxEvent> claimed = outboxEventsClaimer.claimEvents();

        assertThat(claimed)
                .extracting(OutboxEvent::getId)
                .contains(pending.getId());

        assertThat(claimed)
                .extracting(OutboxEvent::getId)
                .doesNotContain(published.getId(), processing.getId(), failed.getId());

        OutboxEvent current = outboxEventRepository.findById(pending.getId())
                .orElseThrow();

        assertThat(current.isProcessing()).isTrue();
    }

    @Test
    void claimEvents_shouldAllowOnlyOnePublisherToClaimSameEvent() throws Exception {
        OutboxEvent event = createUserCreatedOutboxEvent();
        OutboxEvent saved = outboxEventRepository.saveAndFlush(event);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            CountDownLatch start = new CountDownLatch(1);

            Callable<List<OutboxEvent>> publisher1 = createClaimTask(start);
            Callable<List<OutboxEvent>> publisher2 = createClaimTask(start);
            Future<List<OutboxEvent>> future1 = executor.submit(publisher1);
            Future<List<OutboxEvent>> future2 = executor.submit(publisher2);

            start.countDown();

            List<OutboxEvent> claimedByPublisher1 = future1.get(10, TimeUnit.SECONDS);
            List<OutboxEvent> claimedByPublisher2 = future2.get(10, TimeUnit.SECONDS);

            int totalClaims = countEvent(claimedByPublisher1, saved.getId())
                    +
                    countEvent(claimedByPublisher2, saved.getId());

            assertThat(totalClaims).isEqualTo(1);

            OutboxEvent current = outboxEventRepository.findById(saved.getId())
                    .orElseThrow();

            assertThat(current.isProcessing()).isTrue();
        } finally {
            executor.shutdownNow();
        }
    }

    private OutboxEvent createUserCreatedOutboxEvent() {
        try {
            UserEvent event = new UserEvent(
                    UUID.randomUUID().toString(),
                    UserEventType.CREATED,
                    UUID.randomUUID().toString(),
                    UUID.randomUUID().toString(),
                    USERNAME + getRandom(),
                    USERNAME + getRandom() + EMAIL,
                    null,
                    Instant.now()
            );

            return new OutboxEvent(event.userId(), "UserCreated", objectMapper.writeValueAsString(event));

        } catch (Exception ex) {
            throw new RuntimeException("Unable to create test outbox event", ex);
        }
    }

    private Callable<List<OutboxEvent>> createClaimTask(CountDownLatch start) {
        return () -> {
            start.await();
            return outboxEventsClaimer.claimEvents();
        };
    }

    private int countEvent(List<OutboxEvent> events, String eventId) {
        return (int) events.stream()
                .filter(event -> event.getId().equals(eventId))
                .count();
    }
}
