package com.pulsepay.analytics.kafka.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.analytics.events.AccountOpenedEvent;
import com.pulsepay.analytics.events.FraudCheckedEvent;
import com.pulsepay.analytics.events.KycCompletedEvent;
import com.pulsepay.analytics.events.NotificationRequestedEvent;
import com.pulsepay.analytics.kafka.consumer.AnalyticsEventConsumer;
import com.pulsepay.analytics.model.AccountAnalytics;
import com.pulsepay.analytics.model.CustomerJourney;
import com.pulsepay.analytics.model.JourneyStatus;
import com.pulsepay.analytics.repository.AccountAnalyticsRepository;
import com.pulsepay.analytics.repository.CustomerJourneyRepository;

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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AnalyticsEventConsumerTest {

    @Mock private AccountAnalyticsRepository accountAnalyticsRepository;
    @Mock private CustomerJourneyRepository customerJourneyRepository;
    @Mock private StringRedisTemplate stringRedisTemplate;
    @Mock private ValueOperations<String, String> valueOps;
    @Mock private ObjectMapper objectMapper;
    @InjectMocks private AnalyticsEventConsumer consumer;

    @BeforeEach
    void setUp() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(false);
    }

    @SuppressWarnings("unchecked")
    private ConsumerRecord<String, Object> mockRecord(String topic, Object value) {
        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.value()).thenReturn(value);
        when(record.topic()).thenReturn(topic);
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);
        return record;
    }

    private AccountAnalytics analyticsWithOpened(long opened) {
        return AccountAnalytics.builder()
                .analyticsId("analytics-" + LocalDate.now())
                .date(LocalDate.now())
                .totalAccountsOpened(opened)
                .totalAccountsApproved(0L)
                .totalAccountsRejected(0L)
                .totalDepositAmount(BigDecimal.ZERO)
                .totalKycApproved(0L)
                .totalKycRejected(0L)
                .totalFraudDetected(0L)
                .build();
    }

    @Test
    void onAccountOpened_new_event_increments_counter() {
        AccountOpenedEvent event = AccountOpenedEvent.builder()
                .eventId("EVT-001").accountId("ACC-001").customerId("CUST-001")
                .accountType("SAVINGS").initialDeposit(BigDecimal.valueOf(500)).build();
        when(objectMapper.convertValue(any(), eq(AccountOpenedEvent.class))).thenReturn(event);

        AccountAnalytics existing = analyticsWithOpened(5L);
        when(accountAnalyticsRepository.findByDate(any(LocalDate.class))).thenReturn(Optional.of(existing));
        when(customerJourneyRepository.findByAccountId("ACC-001")).thenReturn(Optional.empty());

        consumer.onAccountOpened(mockRecord("pulsepay.account.opened", new Object()));

        ArgumentCaptor<AccountAnalytics> captor = ArgumentCaptor.forClass(AccountAnalytics.class);
        verify(accountAnalyticsRepository, atLeastOnce()).save(captor.capture());
        assertThat(captor.getValue().getTotalAccountsOpened()).isEqualTo(6L);
    }

    @Test
    void onAccountOpened_duplicate_event_skipped() {
        AccountOpenedEvent event = AccountOpenedEvent.builder()
                .eventId("EVT-DUP").accountId("ACC-001").customerId("CUST-001").build();
        when(objectMapper.convertValue(any(), eq(AccountOpenedEvent.class))).thenReturn(event);
        when(stringRedisTemplate.hasKey("analytics:processed:EVT-DUP")).thenReturn(true);

        consumer.onAccountOpened(mockRecord("pulsepay.account.opened", new Object()));

        verify(accountAnalyticsRepository, never()).save(any());
    }

    @Test
    void onAccountOpened_no_existing_analytics_creates_new() {
        AccountOpenedEvent event = AccountOpenedEvent.builder()
                .eventId("EVT-002").accountId("ACC-002").customerId("CUST-002")
                .accountType("CURRENT").initialDeposit(BigDecimal.valueOf(1000)).build();
        when(objectMapper.convertValue(any(), eq(AccountOpenedEvent.class))).thenReturn(event);
        when(accountAnalyticsRepository.findByDate(any(LocalDate.class))).thenReturn(Optional.empty());
        when(customerJourneyRepository.findByAccountId("ACC-002")).thenReturn(Optional.empty());

        consumer.onAccountOpened(mockRecord("pulsepay.account.opened", new Object()));

        ArgumentCaptor<AccountAnalytics> captor = ArgumentCaptor.forClass(AccountAnalytics.class);
        verify(accountAnalyticsRepository, atLeastOnce()).save(captor.capture());
        assertThat(captor.getValue().getTotalAccountsOpened()).isEqualTo(1L);
    }

    @Test
    void consumeUserEvents_login_success_updates_login_analytics() {
        Map<String, Object> payload = Map.of(
                "eventId", "EVT-USER-LOGIN-001",
                "eventType", "USER_LOGIN_SUCCESS",
                "eventVersion", 1,
                "correlationId", "CORR-001");
        AccountAnalytics existing = analyticsWithOpened(0L);
        when(accountAnalyticsRepository.findByDate(any(LocalDate.class))).thenReturn(Optional.of(existing));

        consumer.consumeUserEvents(mockRecord("pulsepay.user.login.success", payload));

        ArgumentCaptor<AccountAnalytics> captor = ArgumentCaptor.forClass(AccountAnalytics.class);
        verify(accountAnalyticsRepository).save(captor.capture());
        assertThat(captor.getValue().getTotalLogins()).isEqualTo(1L);
        assertThat(captor.getValue().getLoginSuccessRate()).isEqualTo(100.0);
        verify(valueOps).set(eq("analytics:processed:EVT-USER-LOGIN-001"), eq("1"),
                eq(24L), eq(java.util.concurrent.TimeUnit.HOURS));
    }

    @Test
    void consumeUserEvents_duplicate_event_does_not_increment_counters() {
        Map<String, Object> payload = Map.of(
                "eventId", "EVT-USER-LOGIN-DUP",
                "eventType", "USER_LOGIN_SUCCESS");
        when(stringRedisTemplate.hasKey("analytics:processed:EVT-USER-LOGIN-DUP")).thenReturn(true);

        consumer.consumeUserEvents(mockRecord("pulsepay.user.login.success", payload));

        verify(accountAnalyticsRepository, never()).save(any());
        verify(valueOps, never()).set(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void consumeUserEvents_persistence_failure_is_rethrown_for_retry() {
        Map<String, Object> payload = Map.of(
                "eventId", "EVT-USER-LOGIN-FAIL",
                "eventType", "USER_LOGIN_FAILED");
        AccountAnalytics existing = analyticsWithOpened(0L);
        when(accountAnalyticsRepository.findByDate(any(LocalDate.class))).thenReturn(Optional.of(existing));
        doThrow(new RuntimeException("database unavailable"))
                .when(accountAnalyticsRepository).save(any(AccountAnalytics.class));

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                consumer.consumeUserEvents(mockRecord("pulsepay.user.login.failed", payload)))
                .isInstanceOf(IllegalStateException.class);

        verify(valueOps, never()).set(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void onKycCompleted_approved_increments_kycApproved() {
        KycCompletedEvent event = KycCompletedEvent.builder()
                .eventId("EVT-KYC-001").accountId("ACC-001").customerId("CUST-001")
                .kycStatus("APPROVED").riskScore(0.2).timestamp(LocalDateTime.now()).build();
        when(objectMapper.convertValue(any(), eq(KycCompletedEvent.class))).thenReturn(event);

        AccountAnalytics existing = analyticsWithOpened(1L);
        when(accountAnalyticsRepository.findByDate(any(LocalDate.class))).thenReturn(Optional.of(existing));
        when(customerJourneyRepository.findByAccountId("ACC-001")).thenReturn(Optional.empty());

        consumer.onKycCompleted(mockRecord("pulsepay.account.kyc.completed", new Object()));

        ArgumentCaptor<AccountAnalytics> captor = ArgumentCaptor.forClass(AccountAnalytics.class);
        verify(accountAnalyticsRepository, atLeastOnce()).save(captor.capture());
        assertThat(captor.getValue().getTotalKycApproved()).isEqualTo(1L);
        assertThat(captor.getValue().getTotalKycRejected()).isEqualTo(0L);
    }

    @Test
    void onKycCompleted_rejected_increments_kycRejected() {
        KycCompletedEvent event = KycCompletedEvent.builder()
                .eventId("EVT-KYC-002").accountId("ACC-001").customerId("CUST-001")
                .kycStatus("REJECTED").riskScore(0.9).timestamp(LocalDateTime.now()).build();
        when(objectMapper.convertValue(any(), eq(KycCompletedEvent.class))).thenReturn(event);

        AccountAnalytics existing = analyticsWithOpened(1L);
        when(accountAnalyticsRepository.findByDate(any(LocalDate.class))).thenReturn(Optional.of(existing));
        when(customerJourneyRepository.findByAccountId("ACC-001")).thenReturn(Optional.empty());

        consumer.onKycCompleted(mockRecord("pulsepay.account.kyc.completed", new Object()));

        ArgumentCaptor<AccountAnalytics> captor = ArgumentCaptor.forClass(AccountAnalytics.class);
        verify(accountAnalyticsRepository, atLeastOnce()).save(captor.capture());
        assertThat(captor.getValue().getTotalKycRejected()).isEqualTo(1L);
        assertThat(captor.getValue().getTotalKycApproved()).isEqualTo(0L);
    }

    @Test
    void onFraudChecked_fraudulent_increments_fraudDetected() {
        FraudCheckedEvent event = FraudCheckedEvent.builder()
                .eventId("EVT-FRAUD-001").accountId("ACC-001")
                .fraudStatus("FRAUDULENT").fraudScore(0.95).timestamp(LocalDateTime.now()).build();
        when(objectMapper.convertValue(any(), eq(FraudCheckedEvent.class))).thenReturn(event);

        AccountAnalytics existing = analyticsWithOpened(1L);
        when(accountAnalyticsRepository.findByDate(any(LocalDate.class))).thenReturn(Optional.of(existing));
        when(customerJourneyRepository.findByAccountId("ACC-001")).thenReturn(Optional.empty());

        consumer.onFraudChecked(mockRecord("pulsepay.account.fraud.checked", new Object()));

        ArgumentCaptor<AccountAnalytics> captor = ArgumentCaptor.forClass(AccountAnalytics.class);
        verify(accountAnalyticsRepository, atLeastOnce()).save(captor.capture());
        assertThat(captor.getValue().getTotalFraudDetected()).isEqualTo(1L);
    }

    @Test
    void onFraudChecked_clear_no_fraud_increment() {
        FraudCheckedEvent event = FraudCheckedEvent.builder()
                .eventId("EVT-FRAUD-002").accountId("ACC-001")
                .fraudStatus("CLEAN").fraudScore(0.05).timestamp(LocalDateTime.now()).build();
        when(objectMapper.convertValue(any(), eq(FraudCheckedEvent.class))).thenReturn(event);

        AccountAnalytics existing = analyticsWithOpened(1L);
        when(accountAnalyticsRepository.findByDate(any(LocalDate.class))).thenReturn(Optional.of(existing));
        when(customerJourneyRepository.findByAccountId("ACC-001")).thenReturn(Optional.empty());

        consumer.onFraudChecked(mockRecord("pulsepay.account.fraud.checked", new Object()));

        ArgumentCaptor<AccountAnalytics> captor = ArgumentCaptor.forClass(AccountAnalytics.class);
        verify(accountAnalyticsRepository, atLeastOnce()).save(captor.capture());
        assertThat(captor.getValue().getTotalFraudDetected()).isEqualTo(0L);
    }

    @Test
    void onNotificationRequested_updates_customer_journey() {
        NotificationRequestedEvent event = NotificationRequestedEvent.builder()
                .eventId("EVT-NOTIF-001").accountId("ACC-001")
                .timestamp(LocalDateTime.now()).build();
        when(objectMapper.convertValue(any(), eq(NotificationRequestedEvent.class))).thenReturn(event);

        CustomerJourney journey = CustomerJourney.builder()
                .journeyId("journey-1").accountId("ACC-001").customerId("CUST-001")
                .finalStatus(JourneyStatus.IN_PROGRESS)
                .kycStatus("APPROVED")
                .fraudChecked(LocalDateTime.now().minusMinutes(5))
                .fraudStatus("CLEAN")
                .journeyStarted(LocalDateTime.now().minusMinutes(10))
                .build();
        when(customerJourneyRepository.findByAccountId("ACC-001")).thenReturn(Optional.of(journey));

        consumer.onNotificationRequested(mockRecord("pulsepay.notification.requested", new Object()));

        ArgumentCaptor<CustomerJourney> captor = ArgumentCaptor.forClass(CustomerJourney.class);
        verify(customerJourneyRepository).save(captor.capture());
        assertThat(captor.getValue().getNotificationSent()).isNotNull();
    }
}
