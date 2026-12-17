package com.pulsepay.user.service;

import com.pulsepay.user.event.PasswordResetEvent;
import com.pulsepay.user.event.UserLoginEvent;
import com.pulsepay.user.event.UserLogoutEvent;
import com.pulsepay.user.event.UserRegisteredEvent;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Kafka producer service that publishes user lifecycle events to the user-events topic.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KafkaNotificationService {

    private final KafkaTemplate<Object, Object> kafkaTemplate;

    @Value("${spring.kafka.topics.user-events}")
    private String userEventsTopic;

    /** Publishes a USER_REGISTERED event to the user-events Kafka topic. */
    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<Object, Object>> publishUserRegistered(UserRegisteredEvent event) {
        return send(UserRegisteredEvent.EVENT_TYPE, event.userId(), event);
    }

    /** Publishes a PASSWORD_RESET_REQUESTED event to the user-events Kafka topic. */
    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<Object, Object>> publishPasswordReset(PasswordResetEvent event) {
        return send(PasswordResetEvent.EVENT_TYPE, event.userId(), event);
    }

    /** Publishes a USER_LOGIN event to the user-events Kafka topic. */
    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<Object, Object>> publishUserLogin(UserLoginEvent event) {
        return send(UserLoginEvent.EVENT_TYPE, event.userId(), event);
    }

    /** Publishes a USER_LOGOUT event to the user-events Kafka topic. */
    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<Object, Object>> publishUserLogout(UserLogoutEvent event) {
        return send(UserLogoutEvent.EVENT_TYPE, event.userId(), event);
    }

    /** Sends a payload to the user-events topic using the given key and logs the result or failure. */
    private CompletableFuture<SendResult<Object, Object>> send(String eventType, String key, Object payload) {
        return kafkaTemplate.send(userEventsTopic, key, payload)
                .whenComplete((result, ex) -> {
                    if (ex == null) {
                        log.debug("Event {} published offset={}", eventType,
                                result.getRecordMetadata().offset());
                    } else {
                        log.error("Failed to publish event {}: {}", eventType, ex.getMessage(), ex);
                    }
                });
    }
}
