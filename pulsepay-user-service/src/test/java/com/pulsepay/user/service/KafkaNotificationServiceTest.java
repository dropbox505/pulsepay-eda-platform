package com.pulsepay.user.service;

import com.pulsepay.user.event.PasswordResetEvent;
import com.pulsepay.user.event.UserLoginEvent;
import com.pulsepay.user.event.UserLogoutEvent;
import com.pulsepay.user.event.UserRegisteredEvent;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThatCode;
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

    @InjectMocks
    private KafkaNotificationService service;

    private static final String TOPIC = "pulsepay.user.events";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "userEventsTopic", TOPIC);
        SendResult<Object, Object> mockResult = mock(SendResult.class);
        RecordMetadata meta = new RecordMetadata(new TopicPartition(TOPIC, 0), 0, 0, 0, 0, 0);
        when(mockResult.getRecordMetadata()).thenReturn(meta);
        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.completedFuture(mockResult));
    }

    @Test
    void publishUserRegistered_calls_kafka() {
        UserRegisteredEvent event = UserRegisteredEvent.builder()
                .userId("USER-001")
                .email("test@example.com")
                .phoneNumber("+1234567890")
                .fullName("Test User")
                .registeredAt(Instant.now())
                .build();

        service.publishUserRegistered(event);

        verify(kafkaTemplate).send(TOPIC, "USER-001", event);
    }

    @Test
    void publishPasswordReset_calls_kafka() {
        PasswordResetEvent event = PasswordResetEvent.builder()
                .userId("USER-002")
                .email("test@example.com")
                .fullName("Test User")
                .resetUrl("https://app.pulsepay.com/reset-password?token=reset-tok")
                .requestedAt(Instant.now())
                .build();

        service.publishPasswordReset(event);

        verify(kafkaTemplate).send(TOPIC, "USER-002", event);
    }

    @Test
    void publishUserLogin_calls_kafka() {
        UserLoginEvent event = UserLoginEvent.builder()
                .userId("USER-003")
                .email("test@example.com")
                .loginMethod("PASSWORD")
                .ipAddress("127.0.0.1")
                .loginAt(Instant.now())
                .build();

        service.publishUserLogin(event);

        verify(kafkaTemplate).send(TOPIC, "USER-003", event);
    }

    @Test
    void publishUserLogout_calls_kafka() {
        UserLogoutEvent event = UserLogoutEvent.builder()
                .userId("USER-004")
                .email("test@example.com")
                .logoutMethod(UserLogoutEvent.METHOD_SINGLE)
                .logoutAt(Instant.now())
                .build();

        service.publishUserLogout(event);

        verify(kafkaTemplate).send(TOPIC, "USER-004", event);
    }

    @Test
    void send_failure_does_not_propagate_exception() {
        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Kafka down")));

        UserRegisteredEvent event = UserRegisteredEvent.builder()
                .userId("USER-005")
                .email("fail@example.com")
                .registeredAt(Instant.now())
                .build();

        assertThatCode(() -> service.publishUserRegistered(event)).doesNotThrowAnyException();
    }
}
