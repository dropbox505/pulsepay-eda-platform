package com.pulsepay.notification.service;

import com.pulsepay.notification.entity.NotificationRecord;
import com.pulsepay.notification.entity.NotificationStatus;
import com.pulsepay.notification.events.NotificationDeliveredEvent;
import com.pulsepay.notification.events.NotificationFailedEvent;
import com.pulsepay.notification.kafka.producer.NotificationEventPublisher;
import com.pulsepay.notification.repository.NotificationRecordRepository;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Core application service that handles email/SMS dispatch, notification persistence, and scheduled retries.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationApplicationService {

    private final NotificationRecordRepository notificationRecordRepository;
    private final Optional<JavaMailSender> mailSender;
    private final NotificationEventPublisher notificationEventPublisher;

    /**
     * Sends an HTML email. If mail is not configured, logs gracefully and continues.
     * Delegates to {@link #sendEmail(String, String, String, NotificationRecord)} with no record context.
     */
    @CircuitBreaker(name = "mail-sender")
    public void sendEmail(String to, String subject, String body) {
        sendEmail(to, subject, body, null);
    }

    /**
     * Sends an HTML email with optional NotificationRecord context for event publishing.
     * On success, publishes a {@link NotificationDeliveredEvent}.
     * On failure, publishes a {@link NotificationFailedEvent}.
     */
    public void sendEmail(String to, String subject, String body, NotificationRecord record) {
        if (mailSender.isEmpty()) {
            log.warn("JavaMailSender not configured. Simulating email to={}, subject={}", to, subject);
            return;
        }

        try {
            MimeMessage message = mailSender.get().createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, true);
            mailSender.get().send(message);
            log.info("Email sent successfully to={}, subject={}", to, subject);

            String notificationId = (record != null) ? record.getNotificationId() : UUID.randomUUID().toString();
            String accountId = (record != null && record.getAccountId() != null) ? record.getAccountId() : "";
            String customerId = (record != null && record.getCustomerId() != null) ? record.getCustomerId() : "";
            Instant now = Instant.now();
            notificationEventPublisher.publishDelivered(new NotificationDeliveredEvent(
                    UUID.randomUUID().toString(), "NotificationDelivered",
                    notificationId, accountId, customerId, "EMAIL",
                    now, "SMTP", now, "", 1));

        } catch (MailException e) {
            log.error("Failed to send email to={}, subject={}: {}", to, subject, e.getMessage(), e);

            String notificationId = (record != null) ? record.getNotificationId() : UUID.randomUUID().toString();
            String accountId = (record != null && record.getAccountId() != null) ? record.getAccountId() : "";
            String customerId = (record != null && record.getCustomerId() != null) ? record.getCustomerId() : "";
            int retryCount = (record != null) ? record.getRetryCount() : 0;
            notificationEventPublisher.publishFailed(new NotificationFailedEvent(
                    UUID.randomUUID().toString(), "NotificationFailed",
                    notificationId, accountId, customerId, "EMAIL",
                    e.getMessage(), retryCount, Instant.now(), "", 1));

            throw new RuntimeException("Failed to send email: " + e.getMessage(), e);
        } catch (MessagingException e) {
            log.error("Failed to build email message for to={}: {}", to, e.getMessage(), e);

            String notificationId = (record != null) ? record.getNotificationId() : UUID.randomUUID().toString();
            String accountId = (record != null && record.getAccountId() != null) ? record.getAccountId() : "";
            String customerId = (record != null && record.getCustomerId() != null) ? record.getCustomerId() : "";
            int retryCount = (record != null) ? record.getRetryCount() : 0;
            notificationEventPublisher.publishFailed(new NotificationFailedEvent(
                    UUID.randomUUID().toString(), "NotificationFailed",
                    notificationId, accountId, customerId, "EMAIL",
                    e.getMessage(), retryCount, Instant.now(), "", 1));

            throw new RuntimeException("Failed to build email message: " + e.getMessage(), e);
        }
    }

    /**
     * Simulates sending SMS by logging the message.
     * Delegates to {@link #sendSms(String, String, NotificationRecord)} with no record context.
     */
    public void sendSms(String to, String message) {
        sendSms(to, message, null);
    }

    /**
     * Simulates sending SMS with optional NotificationRecord context for event publishing.
     * On success, publishes a {@link NotificationDeliveredEvent}.
     * On failure, publishes a {@link NotificationFailedEvent}.
     */
    public void sendSms(String to, String message, NotificationRecord record) {
        try {
            log.info("SMS sent to {}: {}", to, message);

            String notificationId = (record != null) ? record.getNotificationId() : UUID.randomUUID().toString();
            String accountId = (record != null && record.getAccountId() != null) ? record.getAccountId() : "";
            String customerId = (record != null && record.getCustomerId() != null) ? record.getCustomerId() : "";
            Instant now = Instant.now();
            notificationEventPublisher.publishDelivered(new NotificationDeliveredEvent(
                    UUID.randomUUID().toString(), "NotificationDelivered",
                    notificationId, accountId, customerId, "SMS",
                    now, "TWILIO", now, "", 1));

        } catch (Exception e) {
            log.error("Failed to send SMS to={}: {}", to, e.getMessage(), e);

            String notificationId = (record != null) ? record.getNotificationId() : UUID.randomUUID().toString();
            String accountId = (record != null && record.getAccountId() != null) ? record.getAccountId() : "";
            String customerId = (record != null && record.getCustomerId() != null) ? record.getCustomerId() : "";
            int retryCount = (record != null) ? record.getRetryCount() : 0;
            notificationEventPublisher.publishFailed(new NotificationFailedEvent(
                    UUID.randomUUID().toString(), "NotificationFailed",
                    notificationId, accountId, customerId, "SMS",
                    e.getMessage(), retryCount, Instant.now(), "", 1));
        }
    }

    /**
     * Saves a NotificationRecord to the database.
     */
    @Transactional
    public NotificationRecord saveNotificationRecord(NotificationRecord record) {
        return notificationRecordRepository.save(record);
    }

    @Transactional
    public NotificationRecord markAsRead(String notificationId) {
        NotificationRecord record = notificationRecordRepository.findByNotificationId(notificationId)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found: " + notificationId));
        record.setRead(true);
        record.setReadAt(LocalDateTime.now());
        return notificationRecordRepository.save(record);
    }

    @Transactional
    public int markAllAsRead(String accountId) {
        List<NotificationRecord> unread = notificationRecordRepository.findByAccountIdAndReadFalse(accountId);
        LocalDateTime now = LocalDateTime.now();
        for (NotificationRecord record : unread) {
            record.setRead(true);
            record.setReadAt(now);
        }
        notificationRecordRepository.saveAll(unread);
        return unread.size();
    }

    /**
     * Scheduled retry mechanism for failed notifications.
     * Runs every 60 seconds. Retries FAILED notifications with retryCount < 3.
     */
    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void retryFailedNotifications() {
        log.debug("Running scheduled retry for failed notifications");

        List<NotificationRecord> failedRecords = notificationRecordRepository
                .findByStatusAndRetryCountLessThan(NotificationStatus.FAILED, 3);

        if (failedRecords.isEmpty()) {
            log.debug("No failed notifications to retry");
            return;
        }

        log.info("Found {} failed notifications to retry", failedRecords.size());

        for (NotificationRecord record : failedRecords) {
            try {
                record.setStatus(NotificationStatus.RETRYING);
                record.setRetryCount(record.getRetryCount() + 1);
                notificationRecordRepository.save(record);

                log.info("Retrying notification: id={}, type={}, attempt={}",
                        record.getNotificationId(), record.getNotificationType(), record.getRetryCount());

                switch (record.getNotificationType()) {
                    case EMAIL -> sendEmail(record.getRecipient(), record.getSubject(), record.getMessage(), record);
                    case SMS -> sendSms(record.getRecipient(), record.getMessage(), record);
                    case PUSH -> log.info("Retrying PUSH notification for recipient={}", record.getRecipient());
                }

                record.setStatus(NotificationStatus.SENT);
                record.setSentAt(LocalDateTime.now());
                record.setFailureReason(null);
                notificationRecordRepository.save(record);

                log.info("Retry succeeded for notification: id={}", record.getNotificationId());

            } catch (Exception e) {
                log.error("Retry failed for notification id={}: {}",
                        record.getNotificationId(), e.getMessage(), e);
                record.setStatus(NotificationStatus.FAILED);
                record.setFailureReason("Retry attempt " + record.getRetryCount() + " failed: " + e.getMessage());
                notificationRecordRepository.save(record);
            }
        }
    }

    /**
     * Returns notification history for a given account.
     */
    @Transactional(readOnly = true)
    public List<NotificationRecord> getNotificationHistory(String accountId) {
        return notificationRecordRepository.findByAccountId(accountId);
    }

    /**
     * Returns a notification by its unique notification ID.
     */
    @Transactional(readOnly = true)
    public Optional<NotificationRecord> getByNotificationId(String notificationId) {
        return notificationRecordRepository.findByNotificationId(notificationId);
    }
}
