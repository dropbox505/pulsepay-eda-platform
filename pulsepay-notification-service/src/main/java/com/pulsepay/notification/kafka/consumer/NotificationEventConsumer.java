package com.pulsepay.notification.kafka.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.notification.entity.NotificationRecord;
import com.pulsepay.notification.entity.NotificationStatus;
import com.pulsepay.notification.entity.NotificationType;
import com.pulsepay.notification.events.AccountOpenedEvent;
import com.pulsepay.notification.events.FraudCheckedEvent;
import com.pulsepay.notification.events.KycCompletedEvent;
import com.pulsepay.notification.events.NotificationRequestedEvent;
import com.pulsepay.notification.service.EmailTemplateService;
import com.pulsepay.notification.service.NotificationApplicationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * Kafka consumer that listens on account and notification topics and dispatches email/SMS notifications accordingly.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventConsumer {

    private static final String IDEMPOTENCY_KEY_PREFIX = "notif:processed:";
    private static final long IDEMPOTENCY_TTL_HOURS = 24L;

    private final NotificationApplicationService notificationApplicationService;
    private final StringRedisTemplate redisTemplate;
    private final EmailTemplateService emailTemplateService;
    private final ObjectMapper objectMapper;

    /** Consumes AccountOpenedEvent from Kafka and dispatches welcome email and SMS to the new customer. */
    @Transactional
    @KafkaListener(
            topics = "pulsepay.account.opened",
            groupId = "notification-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeAccountOpened(ConsumerRecord<String, Object> record) {
        try {
            AccountOpenedEvent event = objectMapper.convertValue(record.value(), AccountOpenedEvent.class);
            if (event == null) {
                log.warn("Received null AccountOpenedEvent, skipping");
                return;
            }

            log.info("Received AccountOpenedEvent: eventId={}, accountId={}, customerId={}",
                    event.getEventId(), event.getAccountId(), event.getCustomerId());

            // Idempotency check
            String idempotencyKey = IDEMPOTENCY_KEY_PREFIX + event.getEventId();
            Boolean alreadyProcessed = redisTemplate.hasKey(idempotencyKey);
            if (Boolean.TRUE.equals(alreadyProcessed)) {
                log.info("Event {} already processed, skipping", event.getEventId());
                return;
            }

            // Build welcome email body
            String emailBody = emailTemplateService.buildAccountWelcomeEmail(
                    event.getCustomerName(), event.getAccountNumber());

            // Create EMAIL notification record
            NotificationRecord emailRecord = NotificationRecord.builder()
                    .notificationId(java.util.UUID.randomUUID().toString())
                    .accountId(event.getAccountId())
                    .customerId(event.getCustomerId())
                    .notificationType(NotificationType.EMAIL)
                    .subject("Welcome to PulsePay!")
                    .message(emailBody)
                    .recipient(event.getCustomerId() + "@bank.com")
                    .status(NotificationStatus.PENDING)
                    .build();

            // Create SMS notification record
            String smsMessage = String.format(
                    "Welcome %s! Your account %s has been initiated. OTP verification required.",
                    event.getCustomerName(), event.getAccountNumber());

            NotificationRecord smsRecord = NotificationRecord.builder()
                    .notificationId(java.util.UUID.randomUUID().toString())
                    .accountId(event.getAccountId())
                    .customerId(event.getCustomerId())
                    .notificationType(NotificationType.SMS)
                    .subject("Account Opened")
                    .message(smsMessage)
                    .recipient(event.getCustomerId())
                    .status(NotificationStatus.PENDING)
                    .build();

            // Send email
            notificationApplicationService.sendEmail(
                    emailRecord.getRecipient(),
                    emailRecord.getSubject(),
                    emailRecord.getMessage()
            );
            emailRecord.setStatus(NotificationStatus.SENT);
            emailRecord.setSentAt(LocalDateTime.now());

            // Send SMS
            notificationApplicationService.sendSms(
                    smsRecord.getRecipient(),
                    smsRecord.getMessage()
            );
            smsRecord.setStatus(NotificationStatus.SENT);
            smsRecord.setSentAt(LocalDateTime.now());

            // Save both records
            notificationApplicationService.saveNotificationRecord(emailRecord);
            notificationApplicationService.saveNotificationRecord(smsRecord);

            // Mark event as processed in Redis
            redisTemplate.opsForValue().set(idempotencyKey, "processed",
                    IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            log.info("Successfully processed AccountOpenedEvent for accountId={}", event.getAccountId());

        } catch (Exception e) {
            log.error("Error processing AccountOpenedEvent from topic={}, partition={}, offset={}: {}",
                    record.topic(), record.partition(), record.offset(), e.getMessage(), e);
            throw new RuntimeException("Failed to process AccountOpenedEvent", e);
        }
    }

    /** Consumes KycCompletedEvent from Kafka and dispatches KYC approval or rejection notifications via email and SMS. */
    @Transactional
    @KafkaListener(
            topics = "pulsepay.account.kyc.completed",
            groupId = "notification-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeKycCompleted(ConsumerRecord<String, Object> record) {
        try {
            KycCompletedEvent event = objectMapper.convertValue(record.value(), KycCompletedEvent.class);
            if (event == null) {
                log.warn("Received null KycCompletedEvent, skipping");
                return;
            }

            log.info("Received KycCompletedEvent: eventId={}, accountId={}, kycStatus={}",
                    event.getEventId(), event.getAccountId(), event.getKycStatus());

            // Idempotency check
            String idempotencyKey = IDEMPOTENCY_KEY_PREFIX + event.getEventId();
            Boolean alreadyProcessed = redisTemplate.hasKey(idempotencyKey);
            if (Boolean.TRUE.equals(alreadyProcessed)) {
                log.info("Event {} already processed, skipping", event.getEventId());
                return;
            }

            String emailSubject;
            String emailBody;
            String smsMessage;

            if ("APPROVED".equalsIgnoreCase(event.getKycStatus())) {
                emailSubject = "KYC Verification Successful - Account Activated";
                emailBody = emailTemplateService.buildKycApprovedEmail(event.getCustomerName());
                smsMessage = String.format(
                        "Dear %s, your KYC verification is successful. Account activated!",
                        event.getCustomerName());
            } else {
                emailSubject = "KYC Verification Failed";
                String reason = event.getRejectionReason() != null
                        ? event.getRejectionReason()
                        : "Documents did not meet requirements";
                emailBody = emailTemplateService.buildKycRejectedEmail(
                        event.getCustomerName(), reason);
                smsMessage = String.format(
                        "Dear %s, KYC verification failed. Reason: %s. Please contact support.",
                        event.getCustomerName(), reason);
            }

            // Create and save email record
            NotificationRecord emailRecord = NotificationRecord.builder()
                    .notificationId(java.util.UUID.randomUUID().toString())
                    .accountId(event.getAccountId())
                    .customerId(event.getCustomerId())
                    .notificationType(NotificationType.EMAIL)
                    .subject(emailSubject)
                    .message(emailBody)
                    .recipient(event.getCustomerId() + "@bank.com")
                    .status(NotificationStatus.PENDING)
                    .build();

            NotificationRecord smsRecord = NotificationRecord.builder()
                    .notificationId(java.util.UUID.randomUUID().toString())
                    .accountId(event.getAccountId())
                    .customerId(event.getCustomerId())
                    .notificationType(NotificationType.SMS)
                    .subject("KYC Status Update")
                    .message(smsMessage)
                    .recipient(event.getCustomerId())
                    .status(NotificationStatus.PENDING)
                    .build();

            notificationApplicationService.sendEmail(
                    emailRecord.getRecipient(),
                    emailRecord.getSubject(),
                    emailRecord.getMessage());
            emailRecord.setStatus(NotificationStatus.SENT);
            emailRecord.setSentAt(LocalDateTime.now());

            notificationApplicationService.sendSms(
                    smsRecord.getRecipient(),
                    smsRecord.getMessage());
            smsRecord.setStatus(NotificationStatus.SENT);
            smsRecord.setSentAt(LocalDateTime.now());

            notificationApplicationService.saveNotificationRecord(emailRecord);
            notificationApplicationService.saveNotificationRecord(smsRecord);

            redisTemplate.opsForValue().set(idempotencyKey, "processed",
                    IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            log.info("Successfully processed KycCompletedEvent for accountId={}, status={}",
                    event.getAccountId(), event.getKycStatus());

        } catch (Exception e) {
            log.error("Error processing KycCompletedEvent from topic={}, partition={}, offset={}: {}",
                    record.topic(), record.partition(), record.offset(), e.getMessage(), e);
            throw new RuntimeException("Failed to process KycCompletedEvent", e);
        }
    }

    /** Consumes FraudCheckedEvent from Kafka and sends urgent fraud-alert email and SMS when fraudulent activity is detected. */
    @Transactional
    @KafkaListener(
            topics = "pulsepay.account.fraud.checked",
            groupId = "notification-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeFraudChecked(ConsumerRecord<String, Object> record) {
        try {
            FraudCheckedEvent event = objectMapper.convertValue(record.value(), FraudCheckedEvent.class);
            if (event == null) {
                log.warn("Received null FraudCheckedEvent, skipping");
                return;
            }

            log.info("Received FraudCheckedEvent: eventId={}, accountId={}, fraudStatus={}",
                    event.getEventId(), event.getAccountId(), event.getFraudStatus());

            // Idempotency check
            String idempotencyKey = IDEMPOTENCY_KEY_PREFIX + event.getEventId();
            Boolean alreadyProcessed = redisTemplate.hasKey(idempotencyKey);
            if (Boolean.TRUE.equals(alreadyProcessed)) {
                log.info("Event {} already processed, skipping", event.getEventId());
                return;
            }

            if ("FRAUDULENT".equalsIgnoreCase(event.getFraudStatus())) {
                String emailBody = emailTemplateService.buildFraudAlertEmail(
                        event.getCustomerId(), event.getAccountId());

                NotificationRecord emailRecord = NotificationRecord.builder()
                        .notificationId(java.util.UUID.randomUUID().toString())
                        .accountId(event.getAccountId())
                        .customerId(event.getCustomerId())
                        .notificationType(NotificationType.EMAIL)
                        .subject("URGENT: Account Flagged for Suspicious Activity")
                        .message(emailBody)
                        .recipient(event.getCustomerId() + "@bank.com")
                        .status(NotificationStatus.PENDING)
                        .build();

                String smsMessage = String.format(
                        "URGENT: Your account %s has been flagged for suspicious activity. " +
                                "Please contact our fraud team immediately.",
                        event.getAccountId());

                NotificationRecord smsRecord = NotificationRecord.builder()
                        .notificationId(java.util.UUID.randomUUID().toString())
                        .accountId(event.getAccountId())
                        .customerId(event.getCustomerId())
                        .notificationType(NotificationType.SMS)
                        .subject("Fraud Alert")
                        .message(smsMessage)
                        .recipient(event.getCustomerId())
                        .status(NotificationStatus.PENDING)
                        .build();

                notificationApplicationService.sendEmail(
                        emailRecord.getRecipient(),
                        emailRecord.getSubject(),
                        emailRecord.getMessage());
                emailRecord.setStatus(NotificationStatus.SENT);
                emailRecord.setSentAt(LocalDateTime.now());

                notificationApplicationService.sendSms(
                        smsRecord.getRecipient(),
                        smsRecord.getMessage());
                smsRecord.setStatus(NotificationStatus.SENT);
                smsRecord.setSentAt(LocalDateTime.now());

                notificationApplicationService.saveNotificationRecord(emailRecord);
                notificationApplicationService.saveNotificationRecord(smsRecord);

                log.warn("Fraud alert notifications sent for accountId={}, fraudScore={}",
                        event.getAccountId(), event.getFraudScore());
            } else {
                log.info("Account {} passed fraud check with status={}, score={}",
                        event.getAccountId(), event.getFraudStatus(), event.getFraudScore());
            }

            redisTemplate.opsForValue().set(idempotencyKey, "processed",
                    IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

        } catch (Exception e) {
            log.error("Error processing FraudCheckedEvent from topic={}, partition={}, offset={}: {}",
                    record.topic(), record.partition(), record.offset(), e.getMessage(), e);
            throw new RuntimeException("Failed to process FraudCheckedEvent", e);
        }
    }

    /** Consumes NotificationRequestedEvent from Kafka and dispatches the requested notification via the appropriate channel. */
    @Transactional
    @KafkaListener(
            topics = "pulsepay.notification.requested",
            groupId = "notification-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeNotificationRequested(ConsumerRecord<String, Object> record) {
        try {
            NotificationRequestedEvent event = objectMapper.convertValue(record.value(), NotificationRequestedEvent.class);
            if (event == null) {
                log.warn("Received null NotificationRequestedEvent, skipping");
                return;
            }

            log.info("Received NotificationRequestedEvent: eventId={}, type={}, accountId={}",
                    event.getEventId(), event.getNotificationType(), event.getAccountId());

            // Idempotency check
            String idempotencyKey = IDEMPOTENCY_KEY_PREFIX + event.getEventId();
            Boolean alreadyProcessed = redisTemplate.hasKey(idempotencyKey);
            if (Boolean.TRUE.equals(alreadyProcessed)) {
                log.info("Event {} already processed, skipping", event.getEventId());
                return;
            }

            NotificationType notificationType;
            try {
                notificationType = NotificationType.valueOf(event.getNotificationType().toUpperCase());
            } catch (IllegalArgumentException e) {
                log.warn("Unknown notification type: {}, defaulting to EMAIL", event.getNotificationType());
                notificationType = NotificationType.EMAIL;
            }

            NotificationRecord notificationRecord = NotificationRecord.builder()
                    .notificationId(java.util.UUID.randomUUID().toString())
                    .accountId(event.getAccountId())
                    .customerId(event.getCustomerId())
                    .notificationType(notificationType)
                    .subject(event.getSubject())
                    .message(event.getMessage())
                    .recipient(event.getRecipient())
                    .status(NotificationStatus.PENDING)
                    .build();

            switch (notificationType) {
                case EMAIL -> {
                    String htmlBody = emailTemplateService.buildGenericEmail(
                            event.getSubject(), event.getMessage());
                    notificationApplicationService.sendEmail(
                            event.getRecipient(), event.getSubject(), htmlBody);
                    notificationRecord.setStatus(NotificationStatus.SENT);
                    notificationRecord.setSentAt(LocalDateTime.now());
                }
                case SMS -> {
                    notificationApplicationService.sendSms(
                            event.getRecipient(), event.getMessage());
                    notificationRecord.setStatus(NotificationStatus.SENT);
                    notificationRecord.setSentAt(LocalDateTime.now());
                }
                case PUSH -> {
                    log.info("PUSH notification requested for recipient={}, message={}",
                            event.getRecipient(), event.getMessage());
                    notificationRecord.setStatus(NotificationStatus.SENT);
                    notificationRecord.setSentAt(LocalDateTime.now());
                }
                default -> {
                    log.warn("Unhandled notification type: {}", notificationType);
                    notificationRecord.setStatus(NotificationStatus.FAILED);
                    notificationRecord.setFailureReason("Unsupported notification type: " + notificationType);
                }
            }

            notificationApplicationService.saveNotificationRecord(notificationRecord);

            redisTemplate.opsForValue().set(idempotencyKey, "processed",
                    IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            log.info("Successfully processed NotificationRequestedEvent for accountId={}, type={}",
                    event.getAccountId(), event.getNotificationType());

        } catch (Exception e) {
            log.error("Error processing NotificationRequestedEvent from topic={}, partition={}, offset={}: {}",
                    record.topic(), record.partition(), record.offset(), e.getMessage(), e);
            throw new RuntimeException("Failed to process NotificationRequestedEvent", e);
        }
    }
}
