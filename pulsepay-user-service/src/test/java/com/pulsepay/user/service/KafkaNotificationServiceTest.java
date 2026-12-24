package com.pulsepay.user.service;

import com.pulsepay.events.config.KafkaTopics;
import com.pulsepay.user.event.UserEventMetadata;
import com.pulsepay.user.event.UserLoginFailedEvent;
import com.pulsepay.user.event.UserLoginSuccessEvent;
import com.pulsepay.user.event.UserLogoutEvent;
import com.pulsepay.user.event.UserPasswordResetRequestedEvent;
import com.pulsepay.user.event.UserRegisteredEvent;
import com.pulsepay.user.event.UserSuspiciousActivityEvent;
import com.pulsepay.user.event.UserUpdatedEvent;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class KafkaNotificationServiceTest {

    @Mock
    private KafkaTemplate<Object, Object> kafkaTemplate;

    @Mock
    private KafkaDltService kafkaDltService;

    @InjectMocks
    private KafkaNotificationService service;

    private static final String REGISTERED_TOPIC = KafkaTopics.USER_REGISTERED;
    private static final String UPDATED_TOPIC = KafkaTopics.USER_UPDATED;
    private static final String LOGIN_SUCCESS_TOPIC = KafkaTopics.USER_LOGIN_SUCCESS;
    private static final String LOGIN_FAILED_TOPIC = KafkaTopics.USER_LOGIN_FAILED;
    private static final String SUSPICIOUS_ACTIVITY_TOPIC = KafkaTopics.USER_SUSPICIOUS_ACTIVITY;
    private static final String LOGOUT_TOPIC = KafkaTopics.USER_LOGOUT;
    private static final String PASSWORD_RESET_REQUESTED_TOPIC = KafkaTopics.USER_PASSWORD_RESET_REQUESTED;

    @BeforeEach
    void setUp() {
        SendResult<Object, Object> mockResult = mock(SendResult.class);
        RecordMetadata meta = new RecordMetadata(new TopicPartition(REGISTERED_TOPIC, 0), 0, 0, 0, 0, 0);
        when(mockResult.getRecordMetadata()).thenReturn(meta);
        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.completedFuture(mockResult));
    }

    @Test
    void publishUserRegistered_calls_kafka() {
        UserEventMetadata metadata = UserEventMetadata.create(UserRegisteredEvent.EVENT_TYPE);
        UserRegisteredEvent event = UserRegisteredEvent.builder()
                .eventId(metadata.eventId())
                .eventType(metadata.eventType())
                .eventVersion(metadata.eventVersion())
                .correlationId(metadata.correlationId())
                .userId("USER-001")
                .email("test@example.com")
                .phoneNumber("+1234567890")
                .fullName("Test User")
                .occurredAt(metadata.occurredAt())
                .build();

        service.publishUserRegistered(event);

        verify(kafkaTemplate).send(REGISTERED_TOPIC, "USER-001", event);
    }

    @Test
    void publishUserUpdated_uses_user_updated_topic() {
        UserEventMetadata metadata = UserEventMetadata.create(UserUpdatedEvent.EVENT_TYPE);
        UserUpdatedEvent event = UserUpdatedEvent.builder()
                .eventId(metadata.eventId())
                .eventType(metadata.eventType())
                .eventVersion(metadata.eventVersion())
                .correlationId(metadata.correlationId())
                .userId("USER-UPDATED")
                .email("updated@example.com")
                .firstName("Updated")
                .lastName("User")
                .occurredAt(metadata.occurredAt())
                .build();

        service.publishUserUpdated(event);

        verify(kafkaTemplate).send(UPDATED_TOPIC, "USER-UPDATED", event);
    }

    @Test
    void publishPasswordReset_calls_kafka() {
        UserEventMetadata metadata = UserEventMetadata.create(UserPasswordResetRequestedEvent.EVENT_TYPE);
        UserPasswordResetRequestedEvent event = UserPasswordResetRequestedEvent.builder()
                .eventId(metadata.eventId())
                .eventType(metadata.eventType())
                .eventVersion(metadata.eventVersion())
                .correlationId(metadata.correlationId())
                .userId("USER-002")
                .email("test@example.com")
                .fullName("Test User")
                .occurredAt(metadata.occurredAt())
                .build();

        service.publishPasswordReset(event);

        verify(kafkaTemplate).send(PASSWORD_RESET_REQUESTED_TOPIC, "USER-002", event);
    }

    @Test
    void publishUserLogin_calls_kafka() {
        UserEventMetadata metadata = UserEventMetadata.create(UserLoginSuccessEvent.EVENT_TYPE);
        UserLoginSuccessEvent event = UserLoginSuccessEvent.builder()
                .eventId(metadata.eventId())
                .eventType(metadata.eventType())
                .eventVersion(metadata.eventVersion())
                .correlationId(metadata.correlationId())
                .userId("USER-003")
                .email("test@example.com")
                .loginMethod("PASSWORD")
                .ipAddress("127.0.0.1")
                .occurredAt(metadata.occurredAt())
                .build();

        service.publishUserLoginSuccess(event);

        verify(kafkaTemplate).send(LOGIN_SUCCESS_TOPIC, "USER-003", event);
    }

    @Test
    void publishUserLogout_calls_kafka() {
        UserEventMetadata metadata = UserEventMetadata.create(UserLogoutEvent.EVENT_TYPE);
        UserLogoutEvent event = UserLogoutEvent.builder()
                .eventId(metadata.eventId())
                .eventType(metadata.eventType())
                .eventVersion(metadata.eventVersion())
                .correlationId(metadata.correlationId())
                .userId("USER-004")
                .email("test@example.com")
                .logoutMethod(UserLogoutEvent.METHOD_SINGLE)
                .occurredAt(metadata.occurredAt())
                .build();

        service.publishUserLogout(event);

        verify(kafkaTemplate).send(LOGOUT_TOPIC, "USER-004", event);
    }

    @Test
    void publishUserLoginFailed_uses_user_login_failed_topic() {
        UserLoginFailedEvent event = UserLoginFailedEvent.builder()
                .eventId("EVT-USER-001")
                .eventType(UserLoginFailedEvent.EVENT_TYPE)
                .eventVersion(UserEventMetadata.CURRENT_VERSION)
                .correlationId("CORR-001")
                .userId("USER-006")
                .email("test@example.com")
                .reason("INVALID_PASSWORD")
                .loginMethod("PASSWORD")
                .occurredAt(Instant.now())
                .build();

        service.publishUserLoginFailed(event);

        verify(kafkaTemplate).send(LOGIN_FAILED_TOPIC, "USER-006", event);
    }

    @Test
    void publishUserLoginFailed_unknown_user_uses_email_key() {
        UserLoginFailedEvent event = UserLoginFailedEvent.builder()
                .eventId("EVT-USER-002")
                .eventType(UserLoginFailedEvent.EVENT_TYPE)
                .eventVersion(UserEventMetadata.CURRENT_VERSION)
                .correlationId("CORR-002")
                .userId(null)
                .email("test@example.com")
                .reason("ACCOUNT_NOT_FOUND")
                .loginMethod("PASSWORD")
                .occurredAt(Instant.now())
                .build();

        service.publishUserLoginFailed(event);

        verify(kafkaTemplate).send(LOGIN_FAILED_TOPIC, "test@example.com", event);
    }

    @Test
    void publishUserSuspiciousActivity_uses_user_topic() {
        UserSuspiciousActivityEvent event = UserSuspiciousActivityEvent.builder()
                .eventId("EVT-USER-003")
                .eventType(UserSuspiciousActivityEvent.EVENT_TYPE)
                .eventVersion(UserEventMetadata.CURRENT_VERSION)
                .correlationId("CORR-003")
                .userId("USER-008")
                .email("test@example.com")
                .reason("SUSPENDED_ACCOUNT_LOGIN_ATTEMPT")
                .loginMethod("PASSWORD")
                .occurredAt(Instant.now())
                .build();

        service.publishUserSuspiciousActivity(event);

        verify(kafkaTemplate).send(SUSPICIOUS_ACTIVITY_TOPIC, "USER-008", event);
    }

    @Test
    void send_failure_is_propagated_to_caller() {
        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Kafka down")));

        UserRegisteredEvent event = UserRegisteredEvent.builder()
                .eventId("EVT-USER-005")
                .eventType(UserRegisteredEvent.EVENT_TYPE)
                .eventVersion(UserEventMetadata.CURRENT_VERSION)
                .correlationId("CORR-005")
                .userId("USER-005")
                .email("fail@example.com")
                .occurredAt(Instant.now())
                .build();

        assertThatThrownBy(() -> service.publishUserRegistered(event))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to publish user event");
    }
}
