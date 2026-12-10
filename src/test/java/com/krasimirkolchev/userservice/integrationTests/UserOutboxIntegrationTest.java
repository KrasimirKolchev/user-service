package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.apicommon.enums.UserEventType;
import com.krasimirkolchev.apicommon.event.UserEvent;
import com.krasimirkolchev.userservice.messaging.OutboxPublisher;
import com.krasimirkolchev.userservice.persistence.OutboxEvent;
import eu.rekawek.toxiproxy.model.ToxicDirection;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.ConsumerFactory;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class UserOutboxIntegrationTest extends BaseIntegrationTest {
    @Autowired
    private OutboxPublisher outboxPublisher;
    @Value("${spring.kafka.topics.user-events}")
    private String userEventsTopic;
    private KafkaConsumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        Map<String, Object> consumerProps = new HashMap<>();
        consumerProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaBootstrapServers());
        consumerProps.put(ConsumerConfig.GROUP_ID_CONFIG, "outbox-publisher-it-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        consumer = new KafkaConsumer<>(consumerProps);
        consumer.subscribe(List.of(userEventsTopic));
    }

    @AfterEach
    void tearDown() {
        if (consumer != null) {
            consumer.close();
        }
    }

    @Test
    void publish_shouldPublishUserCreatedEventSuccessfully() throws Exception {
        String userId = UUID.randomUUID().toString();
        String keycloakId = UUID.randomUUID().toString();
        String eventId = UUID.randomUUID().toString();
        String username = USERNAME + getRandom();
        String email = username + "@test.com";
        Instant createdAt = Instant.now();

        UserEvent event = new UserEvent(
                eventId,
                UserEventType.CREATED,
                userId,
                keycloakId,
                username,
                email,
                null,
                createdAt
        );

        OutboxEvent outboxEvent = new OutboxEvent(
                userId,
                "UserCreated",
                objectMapper.writeValueAsString(event)
        );

        OutboxEvent saved = outboxEventRepository.saveAndFlush(outboxEvent);

        assertThat(saved.isPublished()).isFalse();
        assertThat(saved.isProcessing()).isFalse();
        assertThat(saved.isFailed()).isFalse();
        assertThat(saved.getRetryCount()).isZero();
        assertThat(saved.getPublishedAt()).isNull();

        outboxPublisher.publish();

        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> {

                    OutboxEvent current = outboxEventRepository.findById(saved.getId())
                            .orElseThrow();

                    assertThat(current.isPublished()).isTrue();
                    assertThat(current.isProcessing()).isFalse();
                    assertThat(current.isFailed()).isFalse();
                    assertThat(current.getRetryCount()).isZero();
                    assertThat(current.getPublishedAt()).isNotNull();
                });
        Map<String, ConsumerRecord<String, String>> records = awaitRecords(Duration.ofSeconds(10), userId);
        UserEvent userEvent = objectMapper.readValue(records.get(userId).value(), UserEvent.class);
        assertThat(records.get(userId)).isNotNull();

        assertThat(userEvent.eventId()).isEqualTo(eventId);
        assertThat(userEvent.keycloakId()).isEqualTo(keycloakId);
        assertThat(userEvent.userId()).isEqualTo(userId);
        assertThat(userEvent.username()).isEqualTo(username);
        assertThat(userEvent.email()).isEqualTo(email);
    }

    @Test
    void publish_shouldNotPublishAlreadyPublishedEvent() {
        String userId = UUID.randomUUID().toString();

        OutboxEvent event = createUserCreatedOutboxEvent(userId);

        event.setPublished(true);
        event.setProcessing(false);
        event.setFailed(false);
        event.setPublishedAt(Instant.now());

        OutboxEvent saved = outboxEventRepository.saveAndFlush(event);

        outboxPublisher.publish();

        OutboxEvent current = outboxEventRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(current.isPublished()).isTrue();
        assertThat(current.isProcessing()).isFalse();
        assertThat(current.isFailed()).isFalse();
        assertThat(current.getRetryCount()).isZero();
    }

    @Test
    void publish_shouldNotPublishEventCurrentlyBeingProcessed() {
        String userId = UUID.randomUUID().toString();

        OutboxEvent event = createUserCreatedOutboxEvent(userId);

        event.setPublished(false);
        event.setProcessing(true);
        event.setFailed(false);
        event.setRetryCount(0);

        OutboxEvent saved = outboxEventRepository.saveAndFlush(event);

        outboxPublisher.publish();

        OutboxEvent current = outboxEventRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(current.isPublished()).isFalse();
        assertThat(current.isProcessing()).isTrue();
        assertThat(current.isFailed()).isFalse();
        assertThat(current.getRetryCount()).isZero();
    }

    @Test
    void publish_shouldMarkUnsupportedEventTypeAsFailed() throws Exception {
        String userId = UUID.randomUUID().toString();

        String payload = objectMapper.writeValueAsString(
                Map.of(
                        "eventId", UUID.randomUUID().toString(),
                        "userEventType", "UNKNOWN",
                        "userId", userId,
                        "username", "unsupported-user",
                        "email", "unsupported@test.com",
                        "createdAt", Instant.now().toString()
                )
        );

        OutboxEvent event = new OutboxEvent(
                userId,
                "UNKNOWN",
                payload
        );

        OutboxEvent saved = outboxEventRepository.saveAndFlush(event);

        outboxPublisher.publish();

        OutboxEvent current = outboxEventRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(current.isPublished()).isFalse();
        assertThat(current.isProcessing()).isFalse();
        assertThat(current.getRetryCount()).isZero();
        assertThat(current.getPublishedAt()).isNull();
        assertThat(current.isFailed()).isTrue();
        assertThat(current.getFailureReason()).contains("Invalid User Event payload");

        assertThat(awaitRecords(Duration.ofSeconds(10), userId).get(userId)).isNull();
    }

    @Test
    void publish_shouldNotProcessFailedEvent() {
        String userId = UUID.randomUUID().toString();

        OutboxEvent event = createUserCreatedOutboxEvent(userId);

        event.setPublished(false);
        event.setProcessing(false);
        event.setFailed(true);
        event.setRetryCount(0);
        event.setFailureReason("Unsupported outbox event type=UnknownEvent");

        OutboxEvent saved = outboxEventRepository.saveAndFlush(event);

        outboxPublisher.publish();

        OutboxEvent current = outboxEventRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(current.isPublished()).isFalse();
        assertThat(current.isProcessing()).isFalse();
        assertThat(current.isFailed()).isTrue();
        assertThat(current.getRetryCount()).isZero();
        assertThat(current.getFailureReason()).isEqualTo("Unsupported outbox event type=UnknownEvent");
    }

    @Test
    void publish_shouldPublishMultiplePendingEvents() {
        String userId1 = UUID.randomUUID().toString();
        String userId2 = UUID.randomUUID().toString();
        String userId3 = UUID.randomUUID().toString();

        OutboxEvent event1 = createUserCreatedOutboxEvent(userId1);
        OutboxEvent event2 = createUserCreatedOutboxEvent(userId2);
        OutboxEvent event3 = createUserCreatedOutboxEvent(userId3);

        outboxEventRepository.saveAllAndFlush(List.of(event1, event2, event3));

        outboxPublisher.publish();

        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> {
                    OutboxEvent current1 = outboxEventRepository.findById(event1.getId()).orElseThrow();
                    OutboxEvent current2 = outboxEventRepository.findById(event2.getId()).orElseThrow();
                    OutboxEvent current3 = outboxEventRepository.findById(event3.getId()).orElseThrow();

                    assertThat(current1.isPublished()).isTrue();
                    assertThat(current2.isPublished()).isTrue();
                    assertThat(current3.isPublished()).isTrue();

                    assertThat(current1.isProcessing()).isFalse();
                    assertThat(current2.isProcessing()).isFalse();
                    assertThat(current3.isProcessing()).isFalse();

                    assertThat(current1.isFailed()).isFalse();
                    assertThat(current2.isFailed()).isFalse();
                    assertThat(current3.isFailed()).isFalse();
                });

        await().atMost(Duration.ofSeconds(10))
                .pollInterval(Duration.ofSeconds(1))
                .untilAsserted(() -> {
                    assertThat(outboxEventRepository.findById(event1.getId()).orElseThrow().isPublished()).isTrue();
                    assertThat(outboxEventRepository.findById(event2.getId()).orElseThrow().isPublished()).isTrue();
                    assertThat(outboxEventRepository.findById(event3.getId()).orElseThrow().isPublished()).isTrue();
                });
    }

    @Test
    void publish_whenKafkaIsUnavailable_releasesTheEventForRetryAndPublishesOnceKafkaIsBack() throws Exception {
        String userId = UUID.randomUUID().toString();
        String keycloakId = UUID.randomUUID().toString();
        String eventId = UUID.randomUUID().toString();
        String username = USERNAME + getRandom();
        String email = username + EMAIL;
        Instant createdAt = Instant.now();

        UserEvent event = new UserEvent(
                eventId,
                UserEventType.CREATED,
                userId,
                keycloakId,
                username,
                email,
                null,
                createdAt
        );

        OutboxEvent outboxEvent = new OutboxEvent(
                userId,
                UserEventType.CREATED.name(),
                objectMapper.writeValueAsString(event)
        );

        disableKafka();

        OutboxEvent savedEvent = outboxEventRepository.saveAndFlush(outboxEvent);

        assertThat(savedEvent.isPublished()).isFalse();
        assertThat(savedEvent.isProcessing()).isFalse();
        assertThat(savedEvent.isFailed()).isFalse();
        assertThat(savedEvent.getRetryCount()).isZero();
        assertThat(savedEvent.getPublishedAt()).isNull();

        try {
            outboxPublisher.publish();

            await().atMost(Duration.ofSeconds(10))
                    .untilAsserted(() -> {
                        OutboxEvent current = outboxEventRepository.findById(savedEvent.getId())
                                .orElseThrow();

                        assertThat(current.isPublished()).isFalse();
                        assertThat(current.isProcessing()).isFalse();
                        assertThat(current.isFailed()).isFalse();
                        assertThat(current.getRetryCount()).isGreaterThanOrEqualTo(1);
                        assertThat(current.getPublishedAt()).isNull();
                    });

        } finally {
            enableKafka();
        }

        outboxPublisher.publish();

        await().atMost(Duration.ofSeconds(10))
                .pollInterval(Duration.ofSeconds(1))
                .untilAsserted(() -> {
                    OutboxEvent current = outboxEventRepository.findById(savedEvent.getId()).orElseThrow();
                    assertThat(current.isPublished()).isTrue();
                    assertThat(current.isProcessing()).isFalse();
                    assertThat(current.isFailed()).isFalse();
                });
        assertThat(awaitRecords(Duration.ofSeconds(10), userId)).containsKey(userId);
    }

    private static void disableKafka() throws IOException {
        kafkaProxy.toxics().bandwidth("kafka-downstream", ToxicDirection.DOWNSTREAM, 0);
        kafkaProxy.toxics().bandwidth("kafka-upstream", ToxicDirection.UPSTREAM, 0);
    }

    private static void enableKafka() throws IOException {
        kafkaProxy.toxics().get("kafka-downstream").remove();
        kafkaProxy.toxics().get("kafka-upstream").remove();
    }

    private OutboxEvent createUserCreatedOutboxEvent(String userId) {
        try {
            UserEvent event = new UserEvent(
                    UUID.randomUUID().toString(),
                    UserEventType.CREATED,
                    userId,
                    UUID.randomUUID().toString(),
                    USERNAME + getRandom(),
                    USERNAME + getRandom() + EMAIL,
                    null,
                    Instant.now()
            );

            return new OutboxEvent(userId, "UserCreated", objectMapper.writeValueAsString(event));

        } catch (Exception ex) {
            throw new RuntimeException("Unable to create test outbox event", ex);
        }
    }

    private Map<String, ConsumerRecord<String, String>> awaitRecords(Duration timeout, String... keys) {
        Set<String> wanted = Set.of(keys);
        Map<String, ConsumerRecord<String, String>> found = new HashMap<>();
        long deadline = System.nanoTime() + timeout.toNanos();

        while (found.size() < wanted.size() && System.nanoTime() < deadline) {
            for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                if (wanted.contains(record.key())) {
                    found.put(record.key(), record);
                }
            }
        }
        return found;
    }
}
