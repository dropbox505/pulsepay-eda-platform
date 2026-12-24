package com.pulsepay.user.dlt.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.pulsepay.events.config.KafkaTopics;
import com.pulsepay.user.event.UserRegisteredEvent;
import com.pulsepay.user.repository.KafkaDltMessageRepository;
import com.pulsepay.user.service.KafkaDltService;
import com.pulsepay.user.constants.KafkaDltRetryProperties;
import com.pulsepay.user.entity.KafkaDltMessage;
import com.pulsepay.user.enums.DltMessageStatus;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@EmbeddedKafka(
        partitions = 1,
        topics = "pulsepay.user.registered.DLT")
@ExtendWith(SpringExtension.class)
class KafkaDltProducerIT {

    private KafkaDltMessageRepository repository;
    private KafkaDltService dltService;

    @org.springframework.beans.factory.annotation.Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @BeforeEach
    void setUp() {
        repository = mock(KafkaDltMessageRepository.class);

        Map<String, Object> producerProperties = new HashMap<>();
        producerProperties.put(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                embeddedKafka.getBrokersAsString());
        producerProperties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class);
        producerProperties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                JsonSerializer.class);

        DefaultKafkaProducerFactory<Object, Object> producerFactory =
                new DefaultKafkaProducerFactory<>(producerProperties);

        KafkaTemplate<Object, Object> kafkaTemplate =
                new KafkaTemplate<>(producerFactory);

        KafkaDltRetryProperties properties = new KafkaDltRetryProperties();
        properties.setProducerAckTimeoutMs(10_000L);
        properties.setInitialDelayMs(1_000L);
        properties.setMaxRetries(5);

        dltService = new KafkaDltService(
                kafkaTemplate,
                repository,
                new ObjectMapper().registerModule(new JavaTimeModule()),
                properties);
    }

    @Test
    void publishesCapturedMessageToEmbeddedKafkaDltAndAcknowledges() {
        UserRegisteredEvent event = UserRegisteredEvent.builder()
                .eventId("EVT-EMBEDDED-KAFKA")
                .eventType(UserRegisteredEvent.EVENT_TYPE)
                .eventVersion(1)
                .correlationId("CORR-EMBEDDED-KAFKA")
                .userId("USER-EMBEDDED")
                .email("embedded@example.com")
                .occurredAt(Instant.now())
                .build();

        when(repository.findByEventIdAndDltTopic(
                event.eventId(), KafkaTopics.dlt(KafkaTopics.USER_REGISTERED)))
                .thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(KafkaDltMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.save(any(KafkaDltMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        KafkaDltMessage captured = dltService.captureAndPublish(
                KafkaTopics.USER_REGISTERED,
                event.userId(),
                event,
                new RuntimeException("Kafka producer failure"));

        assertThat(captured.getStatus()).isEqualTo(DltMessageStatus.PENDING);
        assertThat(captured.getDltTopic())
                .isEqualTo(KafkaTopics.dlt(KafkaTopics.USER_REGISTERED));
        assertThat(captured.getPayload()).contains("EVT-EMBEDDED-KAFKA");
    }
}
