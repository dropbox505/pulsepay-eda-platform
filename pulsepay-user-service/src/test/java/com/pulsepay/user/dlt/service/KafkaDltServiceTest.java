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

import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class KafkaDltServiceTest {

    @Mock
    private KafkaTemplate<Object, Object> kafkaTemplate;

    @Mock
    private KafkaDltMessageRepository repository;

    private KafkaDltRetryProperties properties;
    private KafkaDltService service;

    @BeforeEach
    void setUp() {
        properties = new KafkaDltRetryProperties();
        properties.setInitialDelayMs(1_000L);
        properties.setMaxBackoffMs(60_000L);
        properties.setBackoffMultiplier(2.0);
        properties.setProducerAckTimeoutMs(1_000L);
        properties.setMaxRetries(3);
        properties.setBatchSize(10);
        service = new KafkaDltService(
                kafkaTemplate,
                repository,
                new ObjectMapper().registerModule(new JavaTimeModule()),
                properties);

        SendResult<Object, Object> sendResult =
                org.mockito.Mockito.mock(SendResult.class);
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(sendResult));
    }

    @Test
    void capturePersistsAndPublishesToCorrespondingDlt() {
        UserRegisteredEvent event = UserRegisteredEvent.builder()
                .eventId("EVT-DLT-001")
                .eventType(UserRegisteredEvent.EVENT_TYPE)
                .eventVersion(1)
                .correlationId("CORR-DLT-001")
                .userId("USER-001")
                .email("test@example.com")
                .occurredAt(Instant.now())
                .build();
        when(repository.findByEventIdAndDltTopic(
                "EVT-DLT-001", KafkaTopics.dlt(KafkaTopics.USER_REGISTERED)))
                .thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(KafkaDltMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.save(any(KafkaDltMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        KafkaDltMessage message = service.captureAndPublish(
                KafkaTopics.USER_REGISTERED, "USER-001", event,
                new RuntimeException("Kafka down"));

        assertThat(message.getOriginalTopic()).isEqualTo(KafkaTopics.USER_REGISTERED);
        assertThat(message.getDltTopic()).isEqualTo(
                KafkaTopics.dlt(KafkaTopics.USER_REGISTERED));
        assertThat(message.getStatus()).isEqualTo(DltMessageStatus.PENDING);
        assertThat(message.getPayload()).contains("EVT-DLT-001");
        verify(kafkaTemplate).send(any(ProducerRecord.class));
    }

    @Test
    void duplicateCaptureReturnsExistingMessage() {
        KafkaDltMessage existing = KafkaDltMessage.builder()
                .id(UUID.randomUUID())
                .eventId("EVT-DUP")
                .dltTopic(KafkaTopics.dlt(KafkaTopics.USER_REGISTERED))
                .status(DltMessageStatus.PENDING)
                .build();
        when(repository.findByEventIdAndDltTopic(
                "EVT-DUP", KafkaTopics.dlt(KafkaTopics.USER_REGISTERED)))
                .thenReturn(Optional.of(existing));

        UserRegisteredEvent event = UserRegisteredEvent.builder()
                .eventId("EVT-DUP")
                .eventType(UserRegisteredEvent.EVENT_TYPE)
                .eventVersion(1)
                .correlationId("CORR-DUP")
                .userId("USER-1")
                .occurredAt(Instant.now())
                .build();

        KafkaDltMessage result = service.captureAndPublish(
                KafkaTopics.USER_REGISTERED, "USER-1", event,
                new RuntimeException("duplicate"));

        assertThat(result).isSameAs(existing);
    }

    @Test
    void successfulRetryIsMarkedRepublished() {
        KafkaDltMessage message = KafkaDltMessage.builder()
                .id(UUID.randomUUID())
                .eventId("EVT-RETRY")
                .originalTopic(KafkaTopics.USER_REGISTERED)
                .dltTopic(KafkaTopics.dlt(KafkaTopics.USER_REGISTERED))
                .messageKey("USER-1")
                .payload("{\"eventId\":\"EVT-RETRY\",\"eventType\":\"USER_REGISTERED\"}")
                .headers("{\"pulsepay.event.id\":\"EVT-RETRY\"}")
                .retryCount(0)
                .maxRetries(3)
                .status(DltMessageStatus.PENDING)
                .nextRetryAt(Instant.now().minusSeconds(1))
                .build();
        when(repository.findEligibleForRetry(any(Instant.class), any(Integer.class)))
                .thenReturn(List.of(message));
        when(repository.saveAndFlush(any(KafkaDltMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.save(any(KafkaDltMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.retryEligibleMessages();

        assertThat(message.getStatus()).isEqualTo(DltMessageStatus.REPUBLISHED);
        assertThat(message.getRetryCount()).isEqualTo(1);
        assertThat(message.getNextRetryAt()).isNull();
    }

    @Test
    void calculateBackoffUsesExponentialDelayAndMaximum() {
        assertThat(service.calculateBackoff(1)).isEqualTo(1_000L);
        assertThat(service.calculateBackoff(2)).isEqualTo(2_000L);
        assertThat(service.calculateBackoff(20)).isEqualTo(60_000L);
    }

    @Test
    void exhaustedRetryIsPreservedForInvestigation() {
        KafkaDltMessage message = KafkaDltMessage.builder()
                .id(UUID.randomUUID())
                .eventId("EVT-EXHAUSTED")
                .originalTopic(KafkaTopics.USER_REGISTERED)
                .dltTopic(KafkaTopics.dlt(KafkaTopics.USER_REGISTERED))
                .messageKey("USER-1")
                .payload("{\"eventId\":\"EVT-EXHAUSTED\"}")
                .headers("{}")
                .retryCount(2)
                .maxRetries(3)
                .status(DltMessageStatus.PENDING)
                .nextRetryAt(Instant.now().minusSeconds(1))
                .build();
        when(repository.findEligibleForRetry(any(Instant.class), any(Integer.class)))
                .thenReturn(List.of(message));
        when(repository.saveAndFlush(any(KafkaDltMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.save(any(KafkaDltMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(
                        new RuntimeException("Broker unavailable")));

        service.retryEligibleMessages();

        assertThat(message.getStatus()).isEqualTo(DltMessageStatus.EXHAUSTED);
        assertThat(message.getRetryCount()).isEqualTo(3);
        assertThat(message.getNextRetryAt()).isNull();
    }
}
