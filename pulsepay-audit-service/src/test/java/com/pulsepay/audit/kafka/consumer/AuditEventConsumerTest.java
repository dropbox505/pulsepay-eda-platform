package com.pulsepay.audit.kafka.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.audit.kafka.consumer.AuditEventConsumer;
import com.pulsepay.audit.model.AuditLog;
import com.pulsepay.audit.service.AuditApplicationService;
import com.pulsepay.audit.service.ChecksumService;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.kafka.support.Acknowledgment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuditEventConsumerTest {

    @Mock private AuditApplicationService auditApplicationService;
    @Mock private ChecksumService checksumService;
    @Mock private StringRedisTemplate stringRedisTemplate;
    @Mock private ValueOperations<String, String> valueOps;
    @Mock private ObjectMapper objectMapper;
    @InjectMocks private AuditEventConsumer consumer;

    @BeforeEach
    void setUp() throws JsonProcessingException {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(false);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(checksumService.calculateChecksum(any(String[].class))).thenReturn("sha256hash");
    }

    @SuppressWarnings("unchecked")
    private ConsumerRecord<String, Object> mockRecord(String topic, String key, Object value) {
        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.key()).thenReturn(key);
        when(record.value()).thenReturn(value);
        when(record.topic()).thenReturn(topic);
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);
        return record;
    }

    @Test
    void consumeAccountEvents_new_event_creates_audit_log() {
        Map<String, Object> payload = Map.of("eventId", "EVT-001");
        ConsumerRecord<String, Object> record = mockRecord("pulsepay.account.opened", "EVT-001", payload);
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.consumeAccountEvents(record, ack);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditApplicationService).createAuditLog(captor.capture());
        assertThat(captor.getValue().getAggregateType()).isEqualTo("ACCOUNT");
        assertThat(captor.getValue().getKafkaTopic()).isEqualTo("pulsepay.account.opened");
        assertThat(captor.getValue().getAction()).isEqualTo("OPENED");
        verify(ack).acknowledge();
    }

    @Test
    void consumeAccountEvents_duplicate_event_skipped() {
        Map<String, Object> payload = Map.of("eventId", "EVT-DUP");
        ConsumerRecord<String, Object> record = mockRecord("pulsepay.account.opened", "EVT-DUP", payload);
        Acknowledgment ack = mock(Acknowledgment.class);
        when(stringRedisTemplate.hasKey("audit:processed:pulsepay.account.opened:EVT-DUP")).thenReturn(true);

        consumer.consumeAccountEvents(record, ack);

        verify(auditApplicationService, never()).createAuditLog(any());
        verify(ack).acknowledge();
    }

    @Test
    void consumeCustomerEvents_creates_audit_with_customer_type() {
        Map<String, Object> payload = Map.of("eventId", "EVT-CUST-001");
        ConsumerRecord<String, Object> record = mockRecord("pulsepay.customer.registered", "EVT-CUST-001", payload);
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.consumeCustomerEvents(record, ack);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditApplicationService).createAuditLog(captor.capture());
        assertThat(captor.getValue().getAggregateType()).isEqualTo("CUSTOMER");
        verify(ack).acknowledge();
    }

    @Test
    void consumeUserEvents_login_success_creates_user_audit_entry() {
        Map<String, Object> payload = Map.of(
                "eventId", "EVT-USER-001",
                "eventType", "USER_LOGIN_SUCCESS",
                "eventVersion", 1,
                "occurredAt", "2026-12-22T12:00:00Z");
        ConsumerRecord<String, Object> record =
                mockRecord("pulsepay.user.login.success", "USER-001", payload);
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.consumeUserEvents(record, ack);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditApplicationService).createAuditLog(captor.capture());
        assertThat(captor.getValue().getAggregateType()).isEqualTo("USER");
        assertThat(captor.getValue().getEventType()).isEqualTo("USER_LOGIN_SUCCESS");
        assertThat(captor.getValue().getAction()).isEqualTo("LOGIN_SUCCESS");
        assertThat(captor.getValue().getActorType()).isEqualTo("CUSTOMER");
        verify(ack).acknowledge();
    }

    @Test
    void consumeUserEvents_duplicate_event_is_not_persisted_twice() {
        Map<String, Object> payload = Map.of(
                "eventId", "EVT-USER-DUP",
                "eventType", "USER_LOGIN_FAILED");
        ConsumerRecord<String, Object> record =
                mockRecord("pulsepay.user.login.failed", "USER-001", payload);
        Acknowledgment ack = mock(Acknowledgment.class);
        when(stringRedisTemplate.hasKey(
                "audit:processed:pulsepay.user.login.failed:EVT-USER-DUP")).thenReturn(true);

        consumer.consumeUserEvents(record, ack);

        verify(auditApplicationService, never()).createAuditLog(any());
        verify(ack).acknowledge();
    }

    @Test
    void consumeUserEvents_missing_event_id_fails_without_acknowledging() {
        ConsumerRecord<String, Object> record = mockRecord(
                "pulsepay.user.login.success", "USER-001", Map.of("eventType", "USER_LOGIN_SUCCESS"));
        Acknowledgment ack = mock(Acknowledgment.class);

        assertThatThrownBy(() -> consumer.consumeUserEvents(record, ack))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Failed to process audit record");

        verify(auditApplicationService, never()).createAuditLog(any());
        verify(ack, never()).acknowledge();
    }

    @Test
    void consumeLegacyUserEvents_drains_old_shared_topic() {
        Map<String, Object> legacyPayload = Map.of(
                "userId", "USER-LEGACY",
                "loginMethod", "PASSWORD",
                "loginAt", "2026-12-22T12:00:00Z");
        ConsumerRecord<String, Object> record = mockRecord("user.events", "USER-LEGACY", legacyPayload);
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.consumeLegacyUserEvents(record, ack);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditApplicationService).createAuditLog(captor.capture());
        assertThat(captor.getValue().getAction()).isEqualTo("LOGIN_SUCCESS");
        assertThat(captor.getValue().getActorType()).isEqualTo("CUSTOMER");
        verify(ack).acknowledge();
    }

    @Test
    void consumeFraudEvents_creates_audit_with_fraud_type() {
        Map<String, Object> payload = Map.of("eventId", "EVT-FRAUD-001");
        ConsumerRecord<String, Object> record = mockRecord("pulsepay.account.fraud.checked", "EVT-FRAUD-001", payload);
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.consumeFraudEvents(record, ack);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditApplicationService).createAuditLog(captor.capture());
        assertThat(captor.getValue().getAggregateType()).isEqualTo("FRAUD");
        verify(ack).acknowledge();
    }

    @Test
    void consumeTransactionEvents_creates_audit_with_transaction_type() {
        Map<String, Object> payload = Map.of("eventId", "EVT-TXN-001");
        ConsumerRecord<String, Object> record = mockRecord("pulsepay.transaction.initiated", "EVT-TXN-001", payload);
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.consumeTransactionEvents(record, ack);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditApplicationService).createAuditLog(captor.capture());
        assertThat(captor.getValue().getAggregateType()).isEqualTo("TRANSACTION");
        verify(ack).acknowledge();
    }

    @Test
    void processAuditRecord_exception_does_not_ack() {
        Map<String, Object> payload = Map.of("eventId", "EVT-EX-001");
        ConsumerRecord<String, Object> record = mockRecord("pulsepay.account.opened", "EVT-EX-001", payload);
        Acknowledgment ack = mock(Acknowledgment.class);
        doThrow(new RuntimeException("DB failure")).when(auditApplicationService).createAuditLog(any());

        assertThatThrownBy(() -> consumer.consumeAccountEvents(record, ack))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Failed to process audit record");

        verify(ack, never()).acknowledge();
    }

    @Test
    void processAuditRecord_null_event_id_generates_random_id() {
        Map<String, Object> payload = Map.of("someField", "someValue");
        ConsumerRecord<String, Object> record = mockRecord("pulsepay.account.opened", "EVT-NOEID", payload);
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.consumeAccountEvents(record, ack);

        verify(auditApplicationService).createAuditLog(any());
        verify(ack).acknowledge();
    }

    @Test
    void deriveAction_account_opened_returns_OPENED() {
        Map<String, Object> payload = Map.of("eventId", "EVT-OPENED");
        ConsumerRecord<String, Object> record = mockRecord("pulsepay.account.opened", "EVT-OPENED", payload);
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.consumeAccountEvents(record, ack);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditApplicationService).createAuditLog(captor.capture());
        assertThat(captor.getValue().getAction()).isEqualTo("OPENED");
    }
}
