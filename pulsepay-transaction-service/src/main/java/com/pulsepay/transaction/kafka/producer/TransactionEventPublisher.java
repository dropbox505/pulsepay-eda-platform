package com.pulsepay.transaction.kafka.producer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.transaction.event.TransactionCompletedEvent;
import com.pulsepay.transaction.event.TransactionFailedEvent;
import com.pulsepay.transaction.event.TransactionInitiatedEvent;
import com.pulsepay.transaction.event.TransactionReversedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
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
    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, String>> publishTransactionInitiated(TransactionInitiatedEvent event) {
        return send(TOPIC_INITIATED, event.transactionId().toString(), event);
    }

    /** Publishes a TransactionCompletedEvent to the transaction completed Kafka topic. */
    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, String>> publishTransactionCompleted(TransactionCompletedEvent event) {
        return send(TOPIC_COMPLETED, event.transactionId().toString(), event);
    }

    /** Publishes a TransactionFailedEvent to the transaction failed Kafka topic. */
    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, String>> publishTransactionFailed(TransactionFailedEvent event) {
        return send(TOPIC_FAILED, event.transactionId().toString(), event);
    }

    /** Publishes a TransactionReversedEvent to the transaction reversed Kafka topic. */
    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, String>> publishTransactionReversed(TransactionReversedEvent event) {
        return send(TOPIC_REVERSED, event.transactionId().toString(), event);
    }

    /** Publishes a pre-serialized raw JSON payload to the specified Kafka topic using the given key. */
    @CircuitBreaker(name = "downstream")
    public void publishRaw(String topic, String key, String payload) {
        try {
            kafkaTemplate.send(topic, key, payload).get(30, TimeUnit.SECONDS);
            log.debug("Published raw event key={} to topic={}", key, topic);
        } catch (Exception ex) {
            throw new RuntimeException("Failed to publish raw event to " + topic, ex);
        }
    }

    /** Serializes the given event object to JSON and sends it to the specified Kafka topic. */
    private CompletableFuture<SendResult<String, String>> send(String topic, String key, Object event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            return kafkaTemplate.send(topic, key, payload)
                    .whenComplete((result, ex) -> {
                        if (ex == null) {
                            log.debug("Published event key={} to topic={}", key, topic);
                        } else {
                            log.error("Failed to publish event to {}: {}", topic, ex.getMessage());
                        }
                    });
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize event for topic " + topic, e);
        }
    }
}
