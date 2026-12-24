package com.pulsepay.user.service;

import java.util.concurrent.ExecutionException;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.pulsepay.events.config.KafkaTopics;
import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.constants.ResilienceConstants;
import com.pulsepay.user.event.UserDomainEvent;
import com.pulsepay.user.event.UserLoginFailedEvent;
import com.pulsepay.user.event.UserLoginSuccessEvent;
import com.pulsepay.user.event.UserLogoutEvent;
import com.pulsepay.user.event.UserPasswordResetRequestedEvent;
import com.pulsepay.user.event.UserRegisteredEvent;
import com.pulsepay.user.event.UserSuspiciousActivityEvent;
import com.pulsepay.user.event.UserUpdatedEvent;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Kafka producer service that publishes user lifecycle events to their domain
 * topics.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KafkaNotificationService {

    private final KafkaTemplate<Object, Object> kafkaTemplate;
    private final KafkaDltService kafkaDltService;

    /** Publishes a USER_REGISTERED event to its Kafka topic. */
    @CircuitBreaker(name = ResilienceConstants.DOWNSTREAM_CIRCUIT_BREAKER)
    public void publishUserRegistered(UserRegisteredEvent event) {
	send(KafkaTopics.USER_REGISTERED, event.userId(), event);
    }

    @CircuitBreaker(name = ResilienceConstants.DOWNSTREAM_CIRCUIT_BREAKER)
    public void publishUserUpdated(UserUpdatedEvent event) {
	send(KafkaTopics.USER_UPDATED, event.userId(), event);
    }

    /** Publishes a PASSWORD_RESET_REQUESTED event to its Kafka topic. */
    @CircuitBreaker(name = ResilienceConstants.DOWNSTREAM_CIRCUIT_BREAKER)
    public void publishPasswordReset(UserPasswordResetRequestedEvent event) {
	send(KafkaTopics.USER_PASSWORD_RESET_REQUESTED, event.userId(), event);
    }

    /** Publishes a successful login event to its Kafka topic. */
    @CircuitBreaker(name = ResilienceConstants.DOWNSTREAM_CIRCUIT_BREAKER)
    public void publishUserLoginSuccess(UserLoginSuccessEvent event) {
	send(KafkaTopics.USER_LOGIN_SUCCESS, event.userId(), event);
    }

    /** Publishes a USER_LOGOUT event to its Kafka topic. */
    @CircuitBreaker(name = ResilienceConstants.DOWNSTREAM_CIRCUIT_BREAKER)
    public void publishUserLogout(UserLogoutEvent event) {
	send(KafkaTopics.USER_LOGOUT, event.userId(), event);
    }

    /** Publishes a failed login event to its Kafka topic. */
    @CircuitBreaker(name = ResilienceConstants.DOWNSTREAM_CIRCUIT_BREAKER)
    public void publishUserLoginFailed(UserLoginFailedEvent event) {
	String key = event.userId() != null ? event.userId() : event.email();
	send(KafkaTopics.USER_LOGIN_FAILED, key, event);
    }

    /** Publishes suspicious user activity to its Kafka topic. */
    @CircuitBreaker(name = ResilienceConstants.DOWNSTREAM_CIRCUIT_BREAKER)
    public void publishUserSuspiciousActivity(UserSuspiciousActivityEvent event) {
	String key = event.userId() != null ? event.userId() : event.email();
	send(KafkaTopics.USER_SUSPICIOUS_ACTIVITY, key, event);
    }

    /**
     * Sends a user event to its configured topic and logs the result or failure.
     */
    private void send(String topic, String key, UserDomainEvent event) {
	try {
	    var result = kafkaTemplate.send(topic, key, event).get();
	    log.debug("Event {} published topic={} offset={}", event.eventType(), topic,
		    result.getRecordMetadata().offset());
	} catch (InterruptedException ex) {
	    Thread.currentThread().interrupt();
	    kafkaDltService.captureAndPublish(topic, key, event, ex);
	    throw new IllegalStateException(ApiMessages.KAFKA_PUBLISH_INTERRUPTED.formatted(event.eventType(), topic),
		    ex);
	} catch (ExecutionException ex) {
	    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
	    log.error("Failed to publish event {} to topic {}: {}", event.eventType(), topic, safeErrorMessage(cause),
		    cause);
	    kafkaDltService.captureAndPublish(topic, key, event, cause);
	    throw new IllegalStateException(ApiMessages.KAFKA_PUBLISH_FAILED.formatted(event.eventType(), topic),
		    cause);
	}
    }

    private String safeErrorMessage(Throwable error) {
	String message = error.getMessage();
	return message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
    }

}
