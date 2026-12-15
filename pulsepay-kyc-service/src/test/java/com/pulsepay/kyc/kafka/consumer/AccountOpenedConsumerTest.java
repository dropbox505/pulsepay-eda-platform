package com.pulsepay.kyc.kafka.consumer;

import com.pulsepay.kyc.entity.KycRecord;
import com.pulsepay.kyc.entity.KycStatus;
import com.pulsepay.kyc.kafka.consumer.AccountOpenedConsumer;
import com.pulsepay.kyc.service.KycApplicationService;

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
import org.springframework.kafka.support.Acknowledgment;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AccountOpenedConsumerTest {

    @Mock private KycApplicationService kycApplicationService;
    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;
    @InjectMocks private AccountOpenedConsumer consumer;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(redisTemplate.hasKey(anyString())).thenReturn(false);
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

    private KycRecord pendingKycRecord() {
        return KycRecord.builder()
                .kycId("KYC-001").accountId("ACC-001")
                .customerId("CUST-001").kycStatus(KycStatus.PENDING).build();
    }

    @Test
    void handleAccountOpened_idempotent_skips() {
        when(redisTemplate.hasKey("kyc:processed:event:EVT-DUP")).thenReturn(true);
        ConsumerRecord<String, Object> record = mockRecord("EVT-DUP", new Object());
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.handleAccountOpened(record, ack);

        verify(kycApplicationService, never()).initiateKyc(anyString(), anyString(), anyString(), anyString());
        verify(ack).acknowledge();
    }

    @Test
    void handleAccountOpened_map_event_initiates_kyc() {
        Map<String, Object> eventMap = Map.of(
                "accountId", "ACC-001",
                "customerId", "CUST-001",
                "customerName", "John Doe",
                "email", "john@example.com"
        );
        ConsumerRecord<String, Object> record = mockRecord("EVT-001", eventMap);
        Acknowledgment ack = mock(Acknowledgment.class);
        when(kycApplicationService.initiateKyc("ACC-001", "CUST-001", "John Doe", "john@example.com"))
                .thenReturn(pendingKycRecord());

        consumer.handleAccountOpened(record, ack);

        verify(kycApplicationService).initiateKyc("ACC-001", "CUST-001", "John Doe", "john@example.com");
        verify(kycApplicationService).performVerification("KYC-001");
        verify(valueOps).set(eq("kyc:processed:event:EVT-001"), eq("processed"), eq(Duration.ofHours(24)));
        verify(ack).acknowledge();
    }

    @Test
    void handleAccountOpened_exception_propagated() {
        Map<String, Object> eventMap = Map.of("accountId", "ACC-ERR", "customerId", "CUST-ERR",
                "customerName", "Error User", "email", "err@example.com");
        ConsumerRecord<String, Object> record = mockRecord("EVT-ERR", eventMap);
        Acknowledgment ack = mock(Acknowledgment.class);
        when(kycApplicationService.initiateKyc(anyString(), anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("DB failure"));

        assertThatThrownBy(() -> consumer.handleAccountOpened(record, ack))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("DB failure");

        verify(ack, never()).acknowledge();
    }

    @Test
    void handleDlt_logs_only() {
        ConsumerRecord<String, Object> record = mockRecord("EVT-DLT", "dlt-payload");

        consumer.handleDlt(record);

        verify(kycApplicationService, never()).initiateKyc(anyString(), anyString(), anyString(), anyString());
    }
}
