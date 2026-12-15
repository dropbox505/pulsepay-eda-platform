package com.pulsepay.user.service;

import com.pulsepay.user.event.PasswordResetEvent;
import com.pulsepay.user.event.UserLoginEvent;
import com.pulsepay.user.event.UserLogoutEvent;
import com.pulsepay.user.event.UserRegisteredEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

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
    public void publishUserRegistered(UserRegisteredEvent event) {
        send(UserRegisteredEvent.EVENT_TYPE, event.userId(), event);
    }

    /** Publishes a PASSWORD_RESET_REQUESTED event to the user-events Kafka topic. */
    public void publishPasswordReset(PasswordResetEvent event) {
        send(PasswordResetEvent.EVENT_TYPE, event.userId(), event);
    }

    /** Publishes a USER_LOGIN event to the user-events Kafka topic. */
    public void publishUserLogin(UserLoginEvent event) {
        send(UserLoginEvent.EVENT_TYPE, event.userId(), event);
    }

    /** Publishes a USER_LOGOUT event to the user-events Kafka topic. */
    public void publishUserLogout(UserLogoutEvent event) {
        send(UserLogoutEvent.EVENT_TYPE, event.userId(), event);
    }

    /** Sends a payload to the user-events topic using the given key and logs the result or failure. */
    private void send(String eventType, String key, Object payload) {
        kafkaTemplate.send(userEventsTopic, key, payload)
                .thenAccept(result -> log.debug("Event {} published offset={}", eventType,
                        result.getRecordMetadata().offset()))
                .exceptionally(ex -> {
                    log.error("Failed to publish event {}: {}", eventType, ex.getMessage());
                    return null;
                });
    }
}
