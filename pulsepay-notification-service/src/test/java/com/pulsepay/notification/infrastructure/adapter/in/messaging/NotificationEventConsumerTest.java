package com.pulsepay.notification.infrastructure.adapter.in.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.notification.application.service.EmailTemplateService;
import com.pulsepay.notification.application.service.NotificationApplicationService;
import com.pulsepay.notification.infrastructure.adapter.in.messaging.event.AccountOpenedEvent;
import com.pulsepay.notification.infrastructure.adapter.in.messaging.event.FraudCheckedEvent;
import com.pulsepay.notification.infrastructure.adapter.in.messaging.event.KycCompletedEvent;
import com.pulsepay.notification.infrastructure.adapter.in.messaging.event.NotificationRequestedEvent;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationEventConsumerTest {

    @Mock private NotificationApplicationService notificationApplicationService;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;
    @Mock private EmailTemplateService emailTemplateService;
    @Mock private ObjectMapper objectMapper;
    @InjectMocks private NotificationEventConsumer consumer;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(redisTemplate.hasKey(anyString())).thenReturn(false);
        when(emailTemplateService.buildAccountWelcomeEmail(any(), any())).thenReturn("<html>welcome</html>");
        when(emailTemplateService.buildKycApprovedEmail(any())).thenReturn("<html>approved</html>");
        when(emailTemplateService.buildKycRejectedEmail(any(), any())).thenReturn("<html>rejected</html>");
        when(emailTemplateService.buildFraudAlertEmail(any(), any())).thenReturn("<html>fraud</html>");
        when(emailTemplateService.buildGenericEmail(any(), any())).thenReturn("<html>generic</html>");
    }

    @SuppressWarnings("unchecked")
    private ConsumerRecord<String, Object> mockRecord(Object value) {
        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.value()).thenReturn(value);
        when(record.topic()).thenReturn("pulsepay.account.opened");
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);
        return record;
    }

    @Test
    void consumeAccountOpened_new_event_sends_notifications() {
        AccountOpenedEvent event = AccountOpenedEvent.builder()
                .eventId("EVT-001").accountId("ACC-001").customerId("CUST-001")
                .customerName("John").accountNumber("ACC123").build();
        when(objectMapper.convertValue(any(), eq(AccountOpenedEvent.class))).thenReturn(event);

        consumer.consumeAccountOpened(mockRecord(new Object()));

        verify(notificationApplicationService, atLeastOnce()).sendEmail(anyString(), anyString(), anyString());
        verify(notificationApplicationService, atLeastOnce()).sendSms(anyString(), anyString());
        verify(notificationApplicationService, atLeast(2)).saveNotificationRecord(any());
        verify(valueOps).set(eq("notif:processed:EVT-001"), eq("processed"), anyLong(), any());
    }

    @Test
    void consumeAccountOpened_duplicate_event_skipped() {
        AccountOpenedEvent event = AccountOpenedEvent.builder()
                .eventId("EVT-DUP").accountId("ACC-001").customerId("CUST-001").build();
        when(objectMapper.convertValue(any(), eq(AccountOpenedEvent.class))).thenReturn(event);
        when(redisTemplate.hasKey("notif:processed:EVT-DUP")).thenReturn(true);

        consumer.consumeAccountOpened(mockRecord(new Object()));

        verify(notificationApplicationService, never()).sendEmail(anyString(), anyString(), anyString());
        verify(notificationApplicationService, never()).sendSms(anyString(), anyString());
    }

    @Test
    void consumeAccountOpened_null_event_skipped() {
        when(objectMapper.convertValue(any(), eq(AccountOpenedEvent.class))).thenReturn(null);

        consumer.consumeAccountOpened(mockRecord(new Object()));

        verify(notificationApplicationService, never()).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    void consumeKycCompleted_approved_uses_success_subject() {
        KycCompletedEvent event = KycCompletedEvent.builder()
                .eventId("EVT-KYC-001").accountId("ACC-001").customerId("CUST-001")
                .customerName("Jane").kycStatus("APPROVED").build();
        when(objectMapper.convertValue(any(), eq(KycCompletedEvent.class))).thenReturn(event);

        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.value()).thenReturn(new Object());
        when(record.topic()).thenReturn("pulsepay.account.kyc.completed");
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);

        consumer.consumeKycCompleted(record);

        verify(emailTemplateService).buildKycApprovedEmail("Jane");
        verify(notificationApplicationService).sendEmail(anyString(), contains("Successful"), anyString());
    }

    @Test
    void consumeKycCompleted_rejected_uses_failure_subject() {
        KycCompletedEvent event = KycCompletedEvent.builder()
                .eventId("EVT-KYC-002").accountId("ACC-001").customerId("CUST-001")
                .customerName("Bob").kycStatus("REJECTED").rejectionReason("Documents expired").build();
        when(objectMapper.convertValue(any(), eq(KycCompletedEvent.class))).thenReturn(event);

        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.value()).thenReturn(new Object());
        when(record.topic()).thenReturn("pulsepay.account.kyc.completed");
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);

        consumer.consumeKycCompleted(record);

        verify(emailTemplateService).buildKycRejectedEmail("Bob", "Documents expired");
    }

    @Test
    void consumeFraudChecked_fraudulent_sends_alert() {
        FraudCheckedEvent event = FraudCheckedEvent.builder()
                .eventId("EVT-FRAUD-001").accountId("ACC-001").customerId("CUST-001")
                .fraudStatus("FRAUDULENT").fraudScore(0.9).build();
        when(objectMapper.convertValue(any(), eq(FraudCheckedEvent.class))).thenReturn(event);

        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.value()).thenReturn(new Object());
        when(record.topic()).thenReturn("pulsepay.account.fraud.checked");
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);

        consumer.consumeFraudChecked(record);

        verify(notificationApplicationService).sendEmail(anyString(), anyString(), anyString());
        verify(notificationApplicationService).sendSms(anyString(), anyString());
    }

    @Test
    void consumeFraudChecked_non_fraudulent_no_notification() {
        FraudCheckedEvent event = FraudCheckedEvent.builder()
                .eventId("EVT-FRAUD-002").accountId("ACC-001").customerId("CUST-001")
                .fraudStatus("CLEAR").fraudScore(0.1).build();
        when(objectMapper.convertValue(any(), eq(FraudCheckedEvent.class))).thenReturn(event);

        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.value()).thenReturn(new Object());
        when(record.topic()).thenReturn("pulsepay.account.fraud.checked");
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);

        consumer.consumeFraudChecked(record);

        verify(notificationApplicationService, never()).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    void consumeNotificationRequested_email_type_routes_to_email() {
        NotificationRequestedEvent event = NotificationRequestedEvent.builder()
                .eventId("EVT-NOTIF-001").accountId("ACC-001").customerId("CUST-001")
                .notificationType("EMAIL").subject("Test Subject").message("Test message")
                .recipient("test@example.com").build();
        when(objectMapper.convertValue(any(), eq(NotificationRequestedEvent.class))).thenReturn(event);

        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.value()).thenReturn(new Object());
        when(record.topic()).thenReturn("pulsepay.notification.requested");
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);

        consumer.consumeNotificationRequested(record);

        verify(notificationApplicationService).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    void consumeNotificationRequested_sms_type_routes_to_sms() {
        NotificationRequestedEvent event = NotificationRequestedEvent.builder()
                .eventId("EVT-NOTIF-002").accountId("ACC-001").customerId("CUST-001")
                .notificationType("SMS").subject("Test").message("Test SMS").recipient("+1234567890").build();
        when(objectMapper.convertValue(any(), eq(NotificationRequestedEvent.class))).thenReturn(event);

        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.value()).thenReturn(new Object());
        when(record.topic()).thenReturn("pulsepay.notification.requested");
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);

        consumer.consumeNotificationRequested(record);

        verify(notificationApplicationService).sendSms(anyString(), anyString());
        verify(notificationApplicationService, never()).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    void consumeNotificationRequested_unknown_type_defaults_to_email() {
        NotificationRequestedEvent event = NotificationRequestedEvent.builder()
                .eventId("EVT-NOTIF-003").accountId("ACC-001").customerId("CUST-001")
                .notificationType("INVALID").subject("Test").message("Test").recipient("test@example.com").build();
        when(objectMapper.convertValue(any(), eq(NotificationRequestedEvent.class))).thenReturn(event);

        ConsumerRecord<String, Object> record = mock(ConsumerRecord.class);
        when(record.value()).thenReturn(new Object());
        when(record.topic()).thenReturn("pulsepay.notification.requested");
        when(record.partition()).thenReturn(0);
        when(record.offset()).thenReturn(0L);

        consumer.consumeNotificationRequested(record);

        verify(notificationApplicationService).sendEmail(anyString(), anyString(), anyString());
    }
}
