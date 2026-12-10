package com.krasimirkolchev.userservice.integrationTests;

import com.fasterxml.jackson.databind.JsonNode;
import com.krasimirkolchev.apicommon.enums.UserEventType;
import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.dto.UserResponse;
import com.krasimirkolchev.userservice.messaging.OutboxPublisher;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.*;
import static org.assertj.core.api.Assertions.assertThat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class KafkaEventIntegrationTest extends BaseIntegrationTest {
    @Autowired
    private OutboxPublisher outboxPublisher;
    @Value("${spring.kafka.topics.user-events}")
    private String userEventsTopic;

    @Test
    void shouldPublishUserCreatedEventToKafkaAfterRegistration() throws Exception {
        String username = USERNAME + getRandom();
        String email = username + EMAIL;

        CreateUserRequest request = new CreateUserRequest(
                username,
                PASSWORD,
                FIRST_NAME,
                LAST_NAME,
                email
        );

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        outboxPublisher.publish();

        UserResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                UserResponse.class
        );

        assertThat(response.username()).isEqualTo(username);
        assertThat(response.email()).isEqualTo(email);

        ConsumerRecord<String, String> record = awaitForKafkaRecord(response.id(), Duration.ofSeconds(30));

        assertThat(record).isNotNull();
        assertThat(record.key()).isEqualTo(response.id());

        JsonNode json = objectMapper.readTree(record.value());

        assertThat(json.get("eventId")).isNotNull();
        assertThat(json.get("userEventType").asText()).isEqualTo(UserEventType.CREATED.name());
        assertThat(json.get("userId").asText()).isEqualTo(response.id());
        assertThat(json.get("username").asText()).isEqualTo(username);
        assertThat(json.get("email").asText()).isEqualTo(email);
        assertThat(json.get("createdAt")).isNotNull();
    }

    private ConsumerRecord<String, String> awaitForKafkaRecord(String aggregateId, Duration timeout) {
        Map<String, Object> properties = new HashMap<>();

        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "user-outbox-test-" + UUID.randomUUID());
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        ConsumerFactory<String, String> consumerFactory = new DefaultKafkaConsumerFactory<>(properties);

        try (Consumer<String, String> consumer = consumerFactory.createConsumer()) {

            consumer.subscribe(List.of(userEventsTopic));

            long deadline = System.nanoTime() + timeout.toNanos();

            while (System.nanoTime() < deadline) {

                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(250));

                for (ConsumerRecord<String, String> record : records) {

                    if (aggregateId.equals(record.key())) {
                        return record;
                    }
                }
            }

            return null;
        }
    }
}
