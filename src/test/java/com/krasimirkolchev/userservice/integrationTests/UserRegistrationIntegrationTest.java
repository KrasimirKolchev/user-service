package com.krasimirkolchev.userservice.integrationTests;

import com.krasimirkolchev.apicommon.enums.UserEventType;
import com.krasimirkolchev.apicommon.event.UserEvent;
import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.messaging.OutboxPublisher;
import com.krasimirkolchev.userservice.persistence.OutboxEvent;
import com.krasimirkolchev.userservice.persistence.User;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.CreateTopicsResult;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.TopicExistsException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.kafka.support.serializer.JsonDeserializer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.*;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserRegistrationIntegrationTest extends BaseIntegrationTest {
    @Autowired
    private OutboxPublisher outboxPublisher;

    @BeforeAll
    static void createKafkaTopics() throws Exception {
        try (AdminClient admin = AdminClient.create(
                Map.of(
                        AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG,
                        kafka.getBootstrapServers()
                )
        )) {
            List<NewTopic> topics = List.of(
                    new NewTopic("user.events", 1, (short) 1),
                    new NewTopic("wallet.events", 1, (short) 1)
            );

            CreateTopicsResult result = admin.createTopics(topics);

            result.values().forEach((topic, future) -> {
                try {
                    future.get();
                } catch (ExecutionException e) {
                    if (!(e.getCause() instanceof TopicExistsException)) {
                        throw new CompletionException("Failed to create Kafka topic: " + topic, e);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new CompletionException(e);
                }
            });
        }
    }

    @Test
    void registerUser_shouldPersistUserAndCreateOutboxEvent() throws Exception {
        CreateUserRequest request = createUserRequest();

        try (Consumer<String, UserEvent> consumer = createKafkaConsumer()) {

            consumer.subscribe(List.of("user.events"));

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated());

            List<User> users = userRepository.findAll();

            assertThat(users).hasSize(1);

            User user = users.get(0);

            assertThat(user.getUsername()).isEqualTo(request.username());
            assertThat(user.getDeleted()).isFalse();
            assertThat(user.getCreatedAt()).isNotNull();

            List<OutboxEvent> outboxEvents = outboxEventRepository.findAll();

            assertThat(outboxEvents).hasSize(1);
            assertThat(outboxEvents.get(0).getEventType())
                    .isEqualTo(UserEventType.CREATED.name());

            outboxPublisher.publish();

            List<UserEvent> receivedEvents = new ArrayList<>();

            await().atMost(15, TimeUnit.SECONDS)
                    .untilAsserted(() -> {
                        ConsumerRecords<String, UserEvent> records = consumer.poll(Duration.ofMillis(500));

                        records.forEach(record ->
                                receivedEvents.add(record.value())
                        );

                        assertThat(receivedEvents).anySatisfy(event -> {
                            assertThat(event.username()).isEqualTo(request.username());
                            assertThat(event.email()).isEqualTo(request.email());
                        });
                    });

            await().atMost(10, TimeUnit.SECONDS)
                    .untilAsserted(() -> {
                        OutboxEvent updatedEvent = outboxEventRepository.findById(outboxEvents.get(0).getId())
                                .orElseThrow();

                        assertThat(updatedEvent.isPublished()).isTrue();
                        assertThat(updatedEvent.getPublishedAt()).isNotNull();
                    });
        }
    }

    @Test
    void shouldCreateExactlyOneUserWhen20RequestsUseSameUsername() throws Exception {
        int threadCount = 20;

        String username = USERNAME + getRandom();

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<Integer>> futures = new ArrayList<>();

            for (int i = 0; i < threadCount; i++) {

                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();

                    String request = objectMapper.writeValueAsString(
                            new CreateUserRequest(
                                    username,
                                    PASSWORD,
                                    FIRST_NAME,
                                    LAST_NAME,
                                    USERNAME + EMAIL
                            )
                    );

                    return mockMvc.perform(
                                    post("/api/auth/register")
                                            .contentType(MediaType.APPLICATION_JSON)
                                            .content(request)
                            )
                            .andReturn()
                            .getResponse()
                            .getStatus();
                }));
            }

            ready.await();

            start.countDown();

            List<Integer> statuses = new ArrayList<>();

            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }

            long successfulRequests = statuses.stream()
                    .filter(status -> status == 201)
                    .count();

            assertThat(successfulRequests).isEqualTo(1);

            List<User> users = userRepository.findAll()
                    .stream()
                    .filter(user -> username.equals(user.getUsername()))
                    .toList();

            assertThat(users).hasSize(1);

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldCreateExactlyOneUserWhen20RequestsUseSameEmail() throws Exception {
        int threadCount = 20;

        String email = USERNAME + getRandom() + EMAIL;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<Integer>> futures = new ArrayList<>();

            for (int i = 0; i < threadCount; i++) {

                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();

                    String request = objectMapper.writeValueAsString(
                            new CreateUserRequest(
                                    USERNAME + getRandom(),
                                    PASSWORD,
                                    FIRST_NAME,
                                    LAST_NAME,
                                    email
                            )
                    );

                    return mockMvc.perform(post("/api/auth/register")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(request)
                            )
                            .andReturn()
                            .getResponse()
                            .getStatus();
                }));
            }

            ready.await();

            start.countDown();

            List<Integer> statuses = new ArrayList<>();

            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }

            long successfulRequests = statuses.stream()
                    .filter(status -> status == 201)
                    .count();

            assertThat(successfulRequests).isEqualTo(1);

            List<User> users = userRepository.findAll()
                    .stream()
                    .filter(user -> email.equals(user.getEmail()))
                    .toList();

            assertThat(users).hasSize(1);

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void registerUser_whenUsernameAlreadyExists_shouldReturnConflictAndNotCreateSecondUser() throws Exception {
        CreateUserRequest firstRequest = createUserRequest();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstRequest)))
                .andExpect(status().isCreated());

        CreateUserRequest duplicateUsernameRequest = new CreateUserRequest(
                firstRequest.username(),
                PASSWORD,
                FIRST_NAME,
                LAST_NAME,
                getRandom() + EMAIL);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateUsernameRequest)))
                .andExpect(status().isConflict());

        assertThat(userRepository.findAll()).hasSize(1);
        assertThat(outboxEventRepository.findAll()).hasSize(1);
    }

    @Test
    void registerUser_whenEmailAlreadyExists_shouldReturnConflictAndNotCreateSecondUser() throws Exception {
        CreateUserRequest firstRequest = createUserRequest();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstRequest)))
                .andExpect(status().isCreated());

        CreateUserRequest duplicateEmailRequest = new CreateUserRequest(
                "testtest",
                "password",
                "first",
                "last",
                firstRequest.email());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateEmailRequest)))
                .andExpect(status().isConflict());

        assertThat(userRepository.findAll()).hasSize(1);
        assertThat(outboxEventRepository.findAll()).hasSize(1);
    }

    @Test
    void registerUser_whenUsernameBlank_shouldReturnBadRequestAndNotPersist() throws Exception {
        CreateUserRequest request = new CreateUserRequest(
                "",
                PASSWORD,
                FIRST_NAME,
                LAST_NAME,
                getRandom() + "@test.com");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        assertThat(userRepository.findAll()).isEmpty();
        assertThat(outboxEventRepository.findAll()).isEmpty();
    }

    @Test
    void registerUser_whenEmailInvalid_shouldReturnBadRequestAndNotPersist() throws Exception {
        CreateUserRequest request = new CreateUserRequest(
                USERNAME + getRandom(),
                PASSWORD,
                FIRST_NAME,
                LAST_NAME,
                "invalid");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        assertThat(userRepository.findAll()).isEmpty();
        assertThat(outboxEventRepository.findAll()).isEmpty();
    }

    @Test
    void registerUser_whenPasswordBlank_shouldReturnBadRequestAndNotPersist() throws Exception {
        CreateUserRequest request = new CreateUserRequest(
                USERNAME,
                "",
                FIRST_NAME,
                LAST_NAME,
                EMAIL);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        assertThat(userRepository.findAll()).isEmpty();
        assertThat(outboxEventRepository.findAll()).isEmpty();
    }

    @Test
    void registerUser_whenRequestBodyMissing_shouldReturnBadRequest() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());

        assertThat(userRepository.findAll()).isEmpty();
        assertThat(outboxEventRepository.findAll()).isEmpty();
    }

    private Consumer<String, UserEvent> createKafkaConsumer() {

        Properties properties = new Properties();

        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "registration-test");
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        JsonDeserializer<UserEvent> deserializer = new JsonDeserializer<>(UserEvent.class, objectMapper);
        deserializer.addTrustedPackages("com.krasimirkolchev.apicommon.event");

        return new KafkaConsumer<>(properties, new StringDeserializer(), deserializer);
    }
}