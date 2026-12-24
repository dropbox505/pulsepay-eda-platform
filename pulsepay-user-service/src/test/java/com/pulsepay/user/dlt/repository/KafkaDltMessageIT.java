package com.pulsepay.user.dlt.repository;

import com.pulsepay.user.entity.KafkaDltMessage;
import com.pulsepay.user.enums.DltMessageStatus;
import com.pulsepay.user.repository.KafkaDltMessageRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.containers.PostgreSQLContainer;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class KafkaDltMessageIT {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("spring.kafka.bootstrap-servers", () -> "localhost:9092");
    }

    @Autowired
    private KafkaDltMessageRepository repository;

    @Test
    void persistsMessageAndEnforcesEventTopicUniqueness() {
        String eventId = "EVT-PG-" + UUID.randomUUID();
        KafkaDltMessage message = KafkaDltMessage.builder()
                .id(UUID.randomUUID())
                .eventId(eventId)
                .originalTopic("pulsepay.user.registered")
                .dltTopic("pulsepay.user.registered.DLT")
                .messageKey("USER-1")
                .payload("{\"eventId\":\"" + eventId + "\"}")
                .headers("{\"pulsepay.event.id\":\"" + eventId + "\"}")
                .errorMessage("Broker unavailable")
                .retryCount(0)
                .maxRetries(5)
                .status(DltMessageStatus.PENDING)
                .nextRetryAt(Instant.now())
                .build();

        repository.saveAndFlush(message);

        assertThat(repository.findByEventIdAndDltTopic(
                eventId, "pulsepay.user.registered.DLT")).isPresent();

        KafkaDltMessage duplicate = KafkaDltMessage.builder()
                .id(UUID.randomUUID())
                .eventId(eventId)
                .originalTopic("pulsepay.user.registered")
                .dltTopic("pulsepay.user.registered.DLT")
                .payload("{}")
                .retryCount(0)
                .maxRetries(5)
                .status(DltMessageStatus.PENDING)
                .build();

        assertThatThrownBy(() -> {
            repository.saveAndFlush(duplicate);
        }).isInstanceOf(RuntimeException.class);
    }
}
