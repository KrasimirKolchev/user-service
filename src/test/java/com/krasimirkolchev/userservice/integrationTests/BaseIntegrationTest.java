package com.krasimirkolchev.userservice.integrationTests;

import eu.rekawek.toxiproxy.Proxy;
import eu.rekawek.toxiproxy.ToxiproxyClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krasimirkolchev.userservice.persistence.OutboxEventRepository;
import com.krasimirkolchev.userservice.persistence.UserRepository;
import dasniko.testcontainers.keycloak.KeycloakContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.ToxiproxyContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.ConfluentKafkaContainer;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@Tag("integration")
public abstract class BaseIntegrationTest {

    static final Network network = Network.newNetwork();

    static final ToxiproxyContainer toxiproxy =
            new ToxiproxyContainer(
                    DockerImageName.parse("ghcr.io/shopify/toxiproxy:2.9.0"))
                    .withNetwork(network);

    static MySQLContainer<?> mysql =
            new MySQLContainer<>("mysql:8.0")
                    .withDatabaseName("users_test")
                    .withUsername("root")
                    .withPassword("password");

    static ConfluentKafkaContainer kafka =
            new ConfluentKafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"))
                    .withNetwork(network)
                    .withNetworkAliases("kafka")
                    .withListener("kafka:19092", () -> kafkaProxyAddress());

    static KeycloakContainer keycloak =
            new KeycloakContainer("quay.io/keycloak/keycloak:26.5.5")
                    .withAdminUsername("admin")
                    .withAdminPassword("password")
                    .withRealmImportFile("keycloak/realm-export-test.json");

    protected static Proxy kafkaProxy;

    /*
     * Infrastructure startup order is intentional:
     * Toxiproxy must be started and configured before Kafka,
     * because Kafka advertises the proxy address to clients.
     */
    static {
        mysql.start();
        keycloak.start();
        toxiproxy.start();

        createKafkaProxy();

        kafka.start();
    }

    private static void createKafkaProxy() {
        try {
            ToxiproxyClient client = new ToxiproxyClient(toxiproxy.getHost(), toxiproxy.getControlPort());

            kafkaProxy = client.createProxy(
                    "kafka",
                    "0.0.0.0:8666",
                    "kafka:19092"
            );
        } catch (Exception e) {
            throw new IllegalStateException("Failed to create Kafka Toxiproxy proxy", e);
        }
    }

    private static String kafkaProxyAddress() {
        return toxiproxy.getHost() + ":" + toxiproxy.getMappedPort(8666);
    }

    protected static String kafkaBootstrapServers() {
        return kafkaProxyAddress();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);

        registry.add("spring.flyway.url", mysql::getJdbcUrl);
        registry.add("spring.flyway.user", mysql::getUsername);
        registry.add("spring.flyway.password", mysql::getPassword);

        registry.add("spring.kafka.bootstrap-servers", BaseIntegrationTest::kafkaBootstrapServers);

        registry.add("keycloak.server-url", keycloak::getAuthServerUrl);
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
                () -> keycloak.getAuthServerUrl() + "/realms/fintech-test");
        registry.add("keycloak.admin.client-id", () -> "fintech-backend");
        registry.add("keycloak.admin.client-secret", () -> "SAPqBqZlzbIDAtQ9yBwOgan7JjqKvfDf");
    }

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected OutboxEventRepository outboxEventRepository;
    @Autowired
    protected ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        userRepository.deleteAllInBatch();
        outboxEventRepository.deleteAllInBatch();
    }

    @AfterEach
    void tearDown() {
        userRepository.deleteAllInBatch();
        outboxEventRepository.deleteAllInBatch();
    }
}