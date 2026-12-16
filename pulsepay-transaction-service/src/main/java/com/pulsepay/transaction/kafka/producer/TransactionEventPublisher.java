package com.pulsepay.transaction.kafka.producer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.transaction.event.TransactionCompletedEvent;
import com.pulsepay.transaction.event.TransactionFailedEvent;
import com.pulsepay.transaction.event.TransactionInitiatedEvent;
import com.pulsepay.transaction.event.TransactionReversedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Kafka event publisher responsible for serializing and sending transaction lifecycle events to Kafka topics.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TransactionEventPublisher {

    public static final String TOPIC_INITIATED = "pulsepay.transaction.initiated";
    public static final String TOPIC_COMPLETED = "pulsepay.transaction.completed";
    public static final String TOPIC_FAILED    = "pulsepay.transaction.failed";
    public static final String TOPIC_REVERSED  = "pulsepay.transaction.reversed";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    /** Publishes a TransactionInitiatedEvent to the transaction initiated Kafka topic. */
    public void publishTransactionInitiated(TransactionInitiatedEvent event) {
        send(TOPIC_INITIATED, event.transactionId().toString(), event);
    }

    /** Publishes a TransactionCompletedEvent to the transaction completed Kafka topic. */
    public void publishTransactionCompleted(TransactionCompletedEvent event) {
        send(TOPIC_COMPLETED, event.transactionId().toString(), event);
    }

    /** Publishes a TransactionFailedEvent to the transaction failed Kafka topic. */
    public void publishTransactionFailed(TransactionFailedEvent event) {
        send(TOPIC_FAILED, event.transactionId().toString(), event);
    }

    /** Publishes a TransactionReversedEvent to the transaction reversed Kafka topic. */
    public void publishTransactionReversed(TransactionReversedEvent event) {
        send(TOPIC_REVERSED, event.transactionId().toString(), event);
    }

    /** Publishes a pre-serialized raw JSON payload to the specified Kafka topic using the given key. */
    public void publishRaw(String topic, String key, String payload) {
        try {
            kafkaTemplate.send(topic, key, payload).get(30, TimeUnit.SECONDS);
            log.debug("Published raw event key={} to topic={}", key, topic);
        } catch (Exception ex) {
            throw new RuntimeException("Failed to publish raw event to " + topic, ex);
        }
    }

    /** Serializes the given event object to JSON and sends it to the specified Kafka topic. */
    private void send(String topic, String key, Object event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(topic, key, payload)
                    .thenAccept(r -> log.debug("Published event key={} to topic={}", key, topic))
                    .exceptionally(ex -> {
                        log.error("Failed to publish event to {}: {}", topic, ex.getMessage());
                        return null;
                    });
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize event for topic " + topic, e);
        }
    }
}
