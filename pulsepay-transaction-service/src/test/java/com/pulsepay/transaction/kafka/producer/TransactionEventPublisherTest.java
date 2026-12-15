package com.pulsepay.transaction.kafka.producer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.transaction.event.TransactionCompletedEvent;
import com.pulsepay.transaction.event.TransactionFailedEvent;
import com.pulsepay.transaction.event.TransactionInitiatedEvent;
import com.pulsepay.transaction.event.TransactionReversedEvent;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TransactionEventPublisherTest {

    @Mock
    KafkaTemplate<String, String> kafkaTemplate;

    @Mock
    ObjectMapper objectMapper;

    @InjectMocks
    TransactionEventPublisher publisher;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
    }

    @Test
    void publishTransactionInitiated_sends_to_correct_topic() throws Exception {
        UUID txnId = UUID.randomUUID();
        TransactionInitiatedEvent event = mock(TransactionInitiatedEvent.class);
        when(event.transactionId()).thenReturn(txnId);
        when(objectMapper.writeValueAsString(event)).thenReturn("{}");

        publisher.publishTransactionInitiated(event);

        verify(kafkaTemplate).send(TransactionEventPublisher.TOPIC_INITIATED, txnId.toString(), "{}");
    }

    @Test
    void publishTransactionCompleted_sends_to_correct_topic() throws Exception {
        UUID txnId = UUID.randomUUID();
        TransactionCompletedEvent event = mock(TransactionCompletedEvent.class);
        when(event.transactionId()).thenReturn(txnId);
        when(objectMapper.writeValueAsString(event)).thenReturn("{}");

        publisher.publishTransactionCompleted(event);

        verify(kafkaTemplate).send(TransactionEventPublisher.TOPIC_COMPLETED, txnId.toString(), "{}");
    }

    @Test
    void publishTransactionFailed_sends_to_correct_topic() throws Exception {
        UUID txnId = UUID.randomUUID();
        TransactionFailedEvent event = mock(TransactionFailedEvent.class);
        when(event.transactionId()).thenReturn(txnId);
        when(objectMapper.writeValueAsString(event)).thenReturn("{}");

        publisher.publishTransactionFailed(event);

        verify(kafkaTemplate).send(TransactionEventPublisher.TOPIC_FAILED, txnId.toString(), "{}");
    }

    @Test
    void publishTransactionReversed_sends_to_correct_topic() throws Exception {
        UUID txnId = UUID.randomUUID();
        TransactionReversedEvent event = mock(TransactionReversedEvent.class);
        when(event.transactionId()).thenReturn(txnId);
        when(objectMapper.writeValueAsString(event)).thenReturn("{}");

        publisher.publishTransactionReversed(event);

        verify(kafkaTemplate).send(TransactionEventPublisher.TOPIC_REVERSED, txnId.toString(), "{}");
    }

    @Test
    void publishRaw_delegates_to_kafka() {
        publisher.publishRaw("custom.topic", "key", "payload");

        verify(kafkaTemplate).send("custom.topic", "key", "payload");
    }

    @Test
    void send_serialization_failure_throws_runtime() throws Exception {
        UUID txnId = UUID.randomUUID();
        TransactionInitiatedEvent event = mock(TransactionInitiatedEvent.class);
        when(event.transactionId()).thenReturn(txnId);
        when(objectMapper.writeValueAsString(event)).thenThrow(mock(JsonProcessingException.class));

        assertThatThrownBy(() -> publisher.publishTransactionInitiated(event))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to serialize");
    }
}
