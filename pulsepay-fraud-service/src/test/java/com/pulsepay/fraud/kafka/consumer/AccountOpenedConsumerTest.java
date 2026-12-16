package com.pulsepay.fraud.kafka.consumer;

import com.pulsepay.fraud.entity.FraudRecord;
import com.pulsepay.fraud.entity.FraudStatus;
import com.pulsepay.fraud.kafka.consumer.AccountOpenedConsumer;
import com.pulsepay.fraud.service.FraudApplicationService;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import com.pulsepay.fraud.repository.ProcessedEventRepository;
import org.springframework.kafka.support.Acknowledgment;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AccountOpenedConsumerTest {

    @Mock private FraudApplicationService fraudApplicationService;
    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;
    @Mock private ProcessedEventRepository processedEventRepository;
    @InjectMocks private AccountOpenedConsumer consumer;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(redisTemplate.hasKey(anyString())).thenReturn(false);
        when(processedEventRepository.findByConsumerAndEventId(anyString(), anyString()))
                .thenReturn(java.util.Optional.empty());
    }

    @SuppressWarnings("unchecked")
    private ConsumerRecord<String, Object> mockRecord(String key, Object value) {
        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.key()).thenReturn(key);
        when(record.value()).thenReturn(value);
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);
        return record;
    }

    private FraudRecord cleanFraudRecord(String accountId) {
        return FraudRecord.builder()
                .fraudId("FRAUD-001").accountId(accountId)
                .customerId("CUST-001").fraudStatus(FraudStatus.CLEAN)
                .fraudScore(0.1).build();
    }

    @Test
    void handleAccountOpened_idempotent_skips() {
        when(processedEventRepository.findByConsumerAndEventId(
                "fraud-account-opened-consumer", "EVT-DUP"))
                .thenReturn(java.util.Optional.of(com.pulsepay.fraud.entity.ProcessedEvent.builder()
                        .eventId("EVT-DUP")
                        .consumer("fraud-account-opened-consumer")
                        .build()));
        ConsumerRecord<String, Object> record = mockRecord("EVT-DUP", new Object());
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.handleAccountOpened(record, ack);

        verify(fraudApplicationService, never()).evaluateFraud(anyString(), anyString(), anyDouble(), anyString());
        verify(ack).acknowledge();
    }

    @Test
    void handleAccountOpened_map_event_evaluates_fraud() {
        Map<String, Object> eventMap = Map.of(
                "accountId", "ACC-001",
                "customerId", "CUST-001",
                "initialDeposit", "1000.0",
                "email", "test@example.com"
        );
        ConsumerRecord<String, Object> record = mockRecord("EVT-001", eventMap);
        Acknowledgment ack = mock(Acknowledgment.class);
        when(fraudApplicationService.evaluateFraud(eq("ACC-001"), eq("CUST-001"), eq(1000.0), eq("test@example.com")))
                .thenReturn(cleanFraudRecord("ACC-001"));

        consumer.handleAccountOpened(record, ack);

        verify(fraudApplicationService).evaluateFraud("ACC-001", "CUST-001", 1000.0, "test@example.com");
        verify(processedEventRepository).save(argThat(event ->
                "EVT-001".equals(event.getEventId())
                        && "fraud-account-opened-consumer".equals(event.getConsumer())));
        verify(ack).acknowledge();
    }

    @Test
    void handleAccountOpened_unknown_event_uses_eventid_as_accountid() {
        ConsumerRecord<String, Object> record = mockRecord("EVT-STR", "plain-string-value");
        Acknowledgment ack = mock(Acknowledgment.class);
        when(fraudApplicationService.evaluateFraud(eq("EVT-STR"), anyString(), anyDouble(), anyString()))
                .thenReturn(cleanFraudRecord("EVT-STR"));

        consumer.handleAccountOpened(record, ack);

        verify(fraudApplicationService).evaluateFraud(eq("EVT-STR"), anyString(), anyDouble(), anyString());
        verify(ack).acknowledge();
    }

    @Test
    void handleAccountOpened_exception_propagated() {
        Map<String, Object> eventMap = Map.of("accountId", "ACC-ERR", "customerId", "CUST-ERR",
                "initialDeposit", "500.0", "email", "err@example.com");
        ConsumerRecord<String, Object> record = mockRecord("EVT-ERR", eventMap);
        Acknowledgment ack = mock(Acknowledgment.class);
        when(fraudApplicationService.evaluateFraud(anyString(), anyString(), anyDouble(), anyString()))
                .thenThrow(new RuntimeException("DB error"));

        assertThatThrownBy(() -> consumer.handleAccountOpened(record, ack))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("DB error");

        verify(ack, never()).acknowledge();
    }

    @Test
    void handleDlt_logs_only() {
        ConsumerRecord<String, Object> record = mockRecord("EVT-DLT", "dlt-payload");

        consumer.handleDlt(record);

        verify(fraudApplicationService, never()).evaluateFraud(anyString(), anyString(), anyDouble(), anyString());
    }
}
