package com.pulsepay.notification.service;

import com.pulsepay.notification.entity.NotificationRecord;
import com.pulsepay.notification.entity.NotificationStatus;
import com.pulsepay.notification.entity.NotificationType;
import com.pulsepay.notification.kafka.producer.NotificationEventPublisher;
import com.pulsepay.notification.repository.NotificationRecordRepository;
import com.pulsepay.notification.service.EmailTemplateService;
import com.pulsepay.notification.service.NotificationApplicationService;

import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationApplicationServiceTest {

    @Mock
    private NotificationRecordRepository notificationRecordRepository;

    @Mock
    private NotificationEventPublisher notificationEventPublisher;

    @Mock
    private JavaMailSender mockMailSender;

    // Service with JavaMailSender present
    private NotificationApplicationService serviceWithMail;
    // Service without JavaMailSender (not configured)
    private NotificationApplicationService serviceNoMail;

    @BeforeEach
    void setUp() {
        serviceWithMail = new NotificationApplicationService(
                notificationRecordRepository,
                Optional.of(mockMailSender),
                notificationEventPublisher);

        serviceNoMail = new NotificationApplicationService(
                notificationRecordRepository,
                Optional.empty(),
                notificationEventPublisher);
    }

    // -------------------------------------------------------------------------
    // sendEmail tests
    // -------------------------------------------------------------------------

    @Test
    void sendEmail_noMailSenderConfigured_logsAndReturns_noEventsPublished() {
        // When mail is not configured, method returns early without publishing any event
        serviceNoMail.sendEmail("user@test.com", "Subject", "<p>Body</p>");

        verifyNoInteractions(notificationEventPublisher);
    }

    @Test
    void sendEmail_success_publishesDeliveredEvent() {
        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(mockMailSender.createMimeMessage()).thenReturn(mimeMessage);
        // send() is void — no-op by default

        serviceWithMail.sendEmail("user@test.com", "Subject", "<p>Body</p>");

        verify(notificationEventPublisher).publishDelivered(any());
        verify(notificationEventPublisher, never()).publishFailed(any());
    }

    @Test
    void sendEmail_withRecord_success_publishesDeliveredEventWithRecordContext() {
        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(mockMailSender.createMimeMessage()).thenReturn(mimeMessage);

        NotificationRecord record = buildRecord("n1", "acc1", "cust1", NotificationType.EMAIL);

        serviceWithMail.sendEmail("user@test.com", "Subject", "<p>Body</p>", record);

        verify(notificationEventPublisher).publishDelivered(any());
    }

    @Test
    void sendEmail_mailFails_publishesFailedEvent_andThrows() {
        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(mockMailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP error")).when(mockMailSender).send(any(MimeMessage.class));

        assertThatThrownBy(() ->
                serviceWithMail.sendEmail("user@test.com", "Subject", "<p>Body</p>"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to send email");

        verify(notificationEventPublisher).publishFailed(any());
        verify(notificationEventPublisher, never()).publishDelivered(any());
    }

    @Test
    void sendEmail_mailFails_withRecord_retryCountFromRecord() {
        NotificationRecord record = buildRecord("n1", "acc1", "cust1", NotificationType.EMAIL);
        record.setRetryCount(2);

        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(mockMailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP error")).when(mockMailSender).send(any(MimeMessage.class));

        assertThatThrownBy(() ->
                serviceWithMail.sendEmail("user@test.com", "Subject", "<p>Body</p>", record))
                .isInstanceOf(RuntimeException.class);

        verify(notificationEventPublisher).publishFailed(any());
    }

    // -------------------------------------------------------------------------
    // sendSms tests
    // -------------------------------------------------------------------------

    @Test
    void sendSms_success_publishesDeliveredEvent() {
        serviceNoMail.sendSms("+1234567890", "Test SMS message");

        verify(notificationEventPublisher).publishDelivered(any());
        verify(notificationEventPublisher, never()).publishFailed(any());
    }

    @Test
    void sendSms_withRecord_success_publishesDeliveredEventWithContext() {
        NotificationRecord record = buildRecord("n1", "acc1", "cust1", NotificationType.SMS);

        serviceNoMail.sendSms("+1234567890", "Test SMS message", record);

        verify(notificationEventPublisher).publishDelivered(any());
    }

    // -------------------------------------------------------------------------
    // saveNotificationRecord tests
    // -------------------------------------------------------------------------

    @Test
    void saveNotificationRecord_delegatesToRepository() {
        NotificationRecord record = buildRecord("n1", "acc1", "cust1", NotificationType.EMAIL);
        when(notificationRecordRepository.save(record)).thenReturn(record);

        NotificationRecord result = serviceNoMail.saveNotificationRecord(record);

        assertThat(result).isSameAs(record);
        verify(notificationRecordRepository).save(record);
    }

    // -------------------------------------------------------------------------
    // retryFailedNotifications tests
    // -------------------------------------------------------------------------

    @Test
    void retryFailedNotifications_noFailedRecords_doesNothing() {
        when(notificationRecordRepository.findByStatusAndRetryCountLessThan(
                NotificationStatus.FAILED, 3))
                .thenReturn(Collections.emptyList());

        serviceNoMail.retryFailedNotifications();

        verify(notificationRecordRepository, never()).save(any());
    }

    @Test
    void retryFailedNotifications_smsRecord_retriesAndSentStatusSet() {
        NotificationRecord record = buildRecord("n1", "acc1", "cust1", NotificationType.SMS);
        record.setStatus(NotificationStatus.FAILED);
        record.setRetryCount(1);

        when(notificationRecordRepository.findByStatusAndRetryCountLessThan(
                NotificationStatus.FAILED, 3))
                .thenReturn(List.of(record));
        when(notificationRecordRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        serviceNoMail.retryFailedNotifications();

        // Should be saved at least twice (RETRYING + SENT)
        verify(notificationRecordRepository, atLeast(2)).save(any());
        assertThat(record.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void retryFailedNotifications_emailRecord_mailNotConfigured_succeeds() {
        // With no mail sender, sendEmail logs and returns without throwing
        NotificationRecord record = buildRecord("n2", "acc2", "cust2", NotificationType.EMAIL);
        record.setStatus(NotificationStatus.FAILED);
        record.setRetryCount(0);
        record.setSubject("Test Subject");
        record.setMessage("<p>body</p>");
        record.setRecipient("user@test.com");

        when(notificationRecordRepository.findByStatusAndRetryCountLessThan(
                NotificationStatus.FAILED, 3))
                .thenReturn(List.of(record));
        when(notificationRecordRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // serviceNoMail: mailSender.isEmpty() → sendEmail returns early
        serviceNoMail.retryFailedNotifications();

        assertThat(record.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void retryFailedNotifications_retryThrows_setsStatusFailedWithReason() {
        NotificationRecord record = buildRecord("n3", "acc3", "cust3", NotificationType.EMAIL);
        record.setStatus(NotificationStatus.FAILED);
        record.setRetryCount(1);
        record.setSubject("Test Subject");
        record.setMessage("<p>body</p>");
        record.setRecipient("user@test.com");

        when(notificationRecordRepository.findByStatusAndRetryCountLessThan(
                NotificationStatus.FAILED, 3))
                .thenReturn(List.of(record));
        when(notificationRecordRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(mockMailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP error")).when(mockMailSender).send(any(MimeMessage.class));

        serviceWithMail.retryFailedNotifications();

        // Last saved record should have FAILED status and failure reason
        ArgumentCaptor<NotificationRecord> captor = ArgumentCaptor.forClass(NotificationRecord.class);
        verify(notificationRecordRepository, atLeast(2)).save(captor.capture());
        List<NotificationRecord> allSaved = captor.getAllValues();
        NotificationRecord lastSaved = allSaved.get(allSaved.size() - 1);
        assertThat(lastSaved.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(lastSaved.getFailureReason()).isNotNull();
    }

    // -------------------------------------------------------------------------
    // getNotificationHistory tests
    // -------------------------------------------------------------------------

    @Test
    void getNotificationHistory_returnsListFromRepository() {
        NotificationRecord r1 = buildRecord("n1", "acc1", "cust1", NotificationType.EMAIL);
        NotificationRecord r2 = buildRecord("n2", "acc1", "cust1", NotificationType.SMS);

        when(notificationRecordRepository.findByAccountId("acc1")).thenReturn(List.of(r1, r2));

        List<NotificationRecord> result = serviceNoMail.getNotificationHistory("acc1");

        assertThat(result).hasSize(2);
        verify(notificationRecordRepository).findByAccountId("acc1");
    }

    @Test
    void getNotificationHistory_noRecords_returnsEmptyList() {
        when(notificationRecordRepository.findByAccountId("accX")).thenReturn(Collections.emptyList());

        List<NotificationRecord> result = serviceNoMail.getNotificationHistory("accX");

        assertThat(result).isEmpty();
    }

    // -------------------------------------------------------------------------
    // getByNotificationId tests
    // -------------------------------------------------------------------------

    @Test
    void getByNotificationId_found_returnsOptionalWithRecord() {
        NotificationRecord record = buildRecord("n1", "acc1", "cust1", NotificationType.EMAIL);
        when(notificationRecordRepository.findByNotificationId("n1")).thenReturn(Optional.of(record));

        Optional<NotificationRecord> result = serviceNoMail.getByNotificationId("n1");

        assertThat(result).isPresent();
        assertThat(result.get().getNotificationId()).isEqualTo("n1");
    }

    @Test
    void getByNotificationId_notFound_returnsEmptyOptional() {
        when(notificationRecordRepository.findByNotificationId("missing")).thenReturn(Optional.empty());

        Optional<NotificationRecord> result = serviceNoMail.getByNotificationId("missing");

        assertThat(result).isEmpty();
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    private NotificationRecord buildRecord(String notificationId, String accountId,
                                           String customerId, NotificationType type) {
        return NotificationRecord.builder()
                .notificationId(notificationId)
                .accountId(accountId)
                .customerId(customerId)
                .notificationType(type)
                .status(NotificationStatus.PENDING)
                .recipient("test@example.com")
                .subject("Test Subject")
                .message("Test body")
                .build();
    }

    // -------------------------------------------------------------------------
    // sendEmail edge-case tests (no-mail-sender path — safe for null/empty inputs)
    // -------------------------------------------------------------------------

    @Test
    void sendEmail_nullToAddress_noMailSender_logsAndReturns() {
        // With no mail sender the method returns before MimeMessageHelper, so null is safe
        serviceNoMail.sendEmail(null, "Subject", "<p>Body</p>");

        verifyNoInteractions(notificationEventPublisher);
    }

    @Test
    void sendEmail_emptyToAddress_noMailSender_logsAndReturns() {
        serviceNoMail.sendEmail("", "Subject", "<p>Body</p>");

        verifyNoInteractions(notificationEventPublisher);
    }

    @Test
    void sendEmail_nullSubject_noMailSender_logsAndReturns() {
        serviceNoMail.sendEmail("user@test.com", null, "<p>Body</p>");

        verifyNoInteractions(notificationEventPublisher);
    }

    @Test
    void sendEmail_veryLongBody_mailSenderConfigured_sendsWithoutTruncation() {
        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(mockMailSender.createMimeMessage()).thenReturn(mimeMessage);

        String longBody = "a".repeat(10_001);
        // Service has no size limit — MimeMessageHelper setText with mock MimeMessage is a no-op
        serviceWithMail.sendEmail("user@test.com", "Subject", longBody);

        verify(notificationEventPublisher).publishDelivered(any());
    }

    // -------------------------------------------------------------------------
    // sendSms edge-case tests
    // -------------------------------------------------------------------------

    @Test
    void sendSms_emptyPhoneNumber_publishesDeliveredEvent() {
        // sendSms only logs and publishes; it does not validate the phone format
        serviceNoMail.sendSms("", "Test SMS message");

        verify(notificationEventPublisher).publishDelivered(any());
    }

    @Test
    void sendSms_invalidPhoneFormat_publishesDeliveredEvent() {
        serviceNoMail.sendSms("not-a-phone", "Test SMS message");

        verify(notificationEventPublisher).publishDelivered(any());
    }

    @Test
    void sendSms_nullMessage_publishesDeliveredEvent() {
        // Null body is passed through without validation at service layer
        serviceNoMail.sendSms("+1234567890", null);

        verify(notificationEventPublisher).publishDelivered(any());
    }

    // -------------------------------------------------------------------------
    // retryFailedNotifications — mixed success/failure scenario
    // -------------------------------------------------------------------------

    @Test
    void retryFailedNotifications_someSucceedSomeFail_allAttempted() {
        // SMS record → succeeds (log-only, no mail required)
        NotificationRecord smsRecord = buildRecord("n1", "acc1", "cust1", NotificationType.SMS);
        smsRecord.setStatus(NotificationStatus.FAILED);
        smsRecord.setRetryCount(1);

        // EMAIL record → fails because SMTP throws
        NotificationRecord emailRecord = buildRecord("n2", "acc2", "cust2", NotificationType.EMAIL);
        emailRecord.setStatus(NotificationStatus.FAILED);
        emailRecord.setRetryCount(0);
        emailRecord.setSubject("Subject");
        emailRecord.setMessage("<p>body</p>");
        emailRecord.setRecipient("user@test.com");

        when(notificationRecordRepository.findByStatusAndRetryCountLessThan(
                NotificationStatus.FAILED, 3))
                .thenReturn(List.of(smsRecord, emailRecord));
        when(notificationRecordRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(mockMailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP down")).when(mockMailSender).send(any(MimeMessage.class));

        serviceWithMail.retryFailedNotifications();

        // Both records should have been touched (at least one save each)
        verify(notificationRecordRepository, atLeast(2)).save(any());
        assertThat(smsRecord.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(emailRecord.getStatus()).isEqualTo(NotificationStatus.FAILED);
    }

    // -------------------------------------------------------------------------
    // getNotificationHistory — mixed-type scenario
    // -------------------------------------------------------------------------

    @Test
    void getNotificationHistory_multipleTypes_returnsAllMixed() {
        NotificationRecord email = buildRecord("n1", "acc1", "cust1", NotificationType.EMAIL);
        NotificationRecord sms   = buildRecord("n2", "acc1", "cust1", NotificationType.SMS);
        NotificationRecord push  = buildRecord("n3", "acc1", "cust1", NotificationType.PUSH);

        when(notificationRecordRepository.findByAccountId("acc1"))
                .thenReturn(List.of(email, sms, push));

        List<NotificationRecord> result = serviceNoMail.getNotificationHistory("acc1");

        assertThat(result).hasSize(3);
        assertThat(result).extracting(NotificationRecord::getNotificationType)
                .containsExactlyInAnyOrder(
                        NotificationType.EMAIL, NotificationType.SMS, NotificationType.PUSH);
    }

    // -------------------------------------------------------------------------
    // EmailTemplateService tests
    // (EmailTemplateService is in the same package, no import needed)
    // -------------------------------------------------------------------------

    @Test
    void emailTemplateService_buildAccountWelcomeEmail_containsNameAndAccountNumber() {
        EmailTemplateService emailTemplateService = new EmailTemplateService();

        String html = emailTemplateService.buildAccountWelcomeEmail("Alice", "ACC-001");

        assertThat(html).contains("Alice");
        assertThat(html).contains("ACC-001");
        assertThat(html).contains("Welcome to PulsePay");
    }

    @Test
    void emailTemplateService_buildKycApprovedEmail_containsCustomerName() {
        EmailTemplateService emailTemplateService = new EmailTemplateService();

        String html = emailTemplateService.buildKycApprovedEmail("Bob");

        assertThat(html).contains("Bob");
        assertThat(html).contains("KYC Verification Successful");
    }

    @Test
    void emailTemplateService_buildKycRejectedEmail_containsNameAndReason() {
        EmailTemplateService emailTemplateService = new EmailTemplateService();

        String html = emailTemplateService.buildKycRejectedEmail("Carol", "Missing ID document");

        assertThat(html).contains("Carol");
        assertThat(html).contains("Missing ID document");
        assertThat(html).contains("KYC Verification Failed");
    }

    @Test
    void emailTemplateService_buildFraudAlertEmail_containsCustomerNameAndAccountId() {
        EmailTemplateService emailTemplateService = new EmailTemplateService();

        String html = emailTemplateService.buildFraudAlertEmail("Dave", "ACC-999");

        assertThat(html).contains("Dave");
        assertThat(html).contains("ACC-999");
        assertThat(html).contains("URGENT");
    }

    @Test
    void emailTemplateService_buildGenericEmail_containsSubjectAndMessage() {
        EmailTemplateService emailTemplateService = new EmailTemplateService();

        String html = emailTemplateService.buildGenericEmail("Test Subject", "Test Message Body");

        assertThat(html).contains("Test Subject");
        assertThat(html).contains("Test Message Body");
    }
}
