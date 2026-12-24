package com.pulsepay.analytics.kafka.consumer;

import com.pulsepay.analytics.events.AccountOpenedEvent;
import com.pulsepay.analytics.events.FraudCheckedEvent;
import com.pulsepay.analytics.events.KycCompletedEvent;
import com.pulsepay.analytics.events.NotificationRequestedEvent;
import com.pulsepay.analytics.model.AccountAnalytics;
import com.pulsepay.analytics.model.CustomerJourney;
import com.pulsepay.analytics.model.JourneyStatus;
import com.pulsepay.analytics.repository.AccountAnalyticsRepository;
import com.pulsepay.analytics.repository.CustomerJourneyRepository;
import com.pulsepay.events.config.KafkaTopics;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Kafka event consumer that processes domain events from multiple topics and updates analytics aggregates and customer journey records accordingly.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnalyticsEventConsumer {

    private static final String REDIS_PROCESSED_KEY_PREFIX = "analytics:processed:";
    private static final long IDEMPOTENCY_TTL_HOURS = 24L;

    private final AccountAnalyticsRepository accountAnalyticsRepository;
    private final CustomerJourneyRepository customerJourneyRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    /** Consumes account-opened events to increment daily account counters, update deposit totals, and initialise the customer journey record. */
    @Transactional
    @KafkaListener(topics = "pulsepay.account.opened", groupId = "analytics-svc-group",
            containerFactory = "kafkaListenerContainerFactory")
    public void onAccountOpened(ConsumerRecord<String, Object> record) {
        try {
            AccountOpenedEvent event = objectMapper.convertValue(record.value(), AccountOpenedEvent.class);
            log.debug("Received AccountOpenedEvent: eventId={}, accountId={}", event.getEventId(), event.getAccountId());

            // Idempotency check
            String redisKey = REDIS_PROCESSED_KEY_PREFIX + event.getEventId();
            Boolean alreadyProcessed = stringRedisTemplate.hasKey(redisKey);
            if (Boolean.TRUE.equals(alreadyProcessed)) {
                log.info("Event {} already processed, skipping", event.getEventId());
                return;
            }

            // Mark event as processed with 24h TTL
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            // Get or create AccountAnalytics for today
            LocalDate today = LocalDate.now();
            AccountAnalytics analytics = accountAnalyticsRepository.findByDate(today)
                    .orElseGet(() -> AccountAnalytics.builder()
                            .analyticsId("analytics-" + today.toString())
                            .date(today)
                            .totalAccountsOpened(0L)
                            .totalAccountsApproved(0L)
                            .totalAccountsRejected(0L)
                            .totalDepositAmount(BigDecimal.ZERO)
                            .totalKycApproved(0L)
                            .totalKycRejected(0L)
                            .totalFraudDetected(0L)
                            .build());

            // Increment totalAccountsOpened
            analytics.setTotalAccountsOpened(analytics.getTotalAccountsOpened() + 1);

            // Update deposit amounts
            BigDecimal deposit = event.getInitialDeposit() != null ? event.getInitialDeposit() : BigDecimal.ZERO;
            BigDecimal newTotalDeposit = analytics.getTotalDepositAmount().add(deposit);
            analytics.setTotalDepositAmount(newTotalDeposit);

            // Recalculate average deposit
            BigDecimal newAvgDeposit = analytics.getTotalAccountsOpened() > 0
                    ? newTotalDeposit.divide(BigDecimal.valueOf(analytics.getTotalAccountsOpened()), 4, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            analytics.setAverageDepositAmount(newAvgDeposit);

            // Update accountsByType JSON map
            Map<String, Long> accountsByTypeMap = parseAccountsByType(analytics.getAccountsByType());
            String accountType = event.getAccountType() != null ? event.getAccountType() : "UNKNOWN";
            accountsByTypeMap.merge(accountType, 1L, Long::sum);
            analytics.setAccountsByType(serializeAccountsByType(accountsByTypeMap));

            accountAnalyticsRepository.save(analytics);

            // Create or update CustomerJourney
            CustomerJourney journey = customerJourneyRepository.findByAccountId(event.getAccountId())
                    .orElseGet(() -> CustomerJourney.builder()
                            .journeyId("journey-" + UUID.randomUUID())
                            .accountId(event.getAccountId())
                            .customerId(event.getCustomerId())
                            .build());

            journey.setJourneyStarted(LocalDateTime.now());
            journey.setAccountCreated(event.getTimestamp());
            journey.setFinalStatus(JourneyStatus.IN_PROGRESS);

            customerJourneyRepository.save(journey);

            log.info("Processed AccountOpenedEvent: accountId={}, today total={}", event.getAccountId(), analytics.getTotalAccountsOpened());

        } catch (Exception e) {
            log.error("Error processing AccountOpenedEvent from topic {}: {}", record.topic(), e.getMessage(), e);
        }
    }

    /** Consumes KYC-completed events to update KYC approval/rejection counts, recalculate the average risk score, and advance the customer journey status. */
    @Transactional
    @KafkaListener(topics = "pulsepay.account.kyc.completed", groupId = "analytics-svc-group",
            containerFactory = "kafkaListenerContainerFactory")
    public void onKycCompleted(ConsumerRecord<String, Object> record) {
        try {
            KycCompletedEvent event = objectMapper.convertValue(record.value(), KycCompletedEvent.class);
            log.debug("Received KycCompletedEvent: eventId={}, accountId={}, kycStatus={}", event.getEventId(), event.getAccountId(), event.getKycStatus());

            // Idempotency check
            String redisKey = REDIS_PROCESSED_KEY_PREFIX + event.getEventId();
            Boolean alreadyProcessed = stringRedisTemplate.hasKey(redisKey);
            if (Boolean.TRUE.equals(alreadyProcessed)) {
                log.info("Event {} already processed, skipping", event.getEventId());
                return;
            }
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            // Update today's AccountAnalytics
            LocalDate today = LocalDate.now();
            AccountAnalytics analytics = accountAnalyticsRepository.findByDate(today)
                    .orElseGet(() -> AccountAnalytics.builder()
                            .analyticsId("analytics-" + today.toString())
                            .date(today)
                            .totalAccountsOpened(0L)
                            .totalAccountsApproved(0L)
                            .totalAccountsRejected(0L)
                            .totalDepositAmount(BigDecimal.ZERO)
                            .totalKycApproved(0L)
                            .totalKycRejected(0L)
                            .totalFraudDetected(0L)
                            .build());

            boolean isApproved = "APPROVED".equalsIgnoreCase(event.getKycStatus());
            if (isApproved) {
                analytics.setTotalKycApproved(analytics.getTotalKycApproved() + 1);
            } else {
                analytics.setTotalKycRejected(analytics.getTotalKycRejected() + 1);
            }

            // Recalculate averageKycRiskScore using running average
            if (event.getRiskScore() != null) {
                long totalKyc = analytics.getTotalKycApproved() + analytics.getTotalKycRejected();
                double oldAvg = analytics.getAverageKycRiskScore() != null ? analytics.getAverageKycRiskScore() : 0.0;
                long oldCount = totalKyc - 1;
                double newAvg = oldCount > 0
                        ? (oldAvg * oldCount + event.getRiskScore()) / totalKyc
                        : event.getRiskScore();
                analytics.setAverageKycRiskScore(newAvg);
            }

            accountAnalyticsRepository.save(analytics);

            // Update CustomerJourney
            customerJourneyRepository.findByAccountId(event.getAccountId()).ifPresent(journey -> {
                journey.setKycCompleted(event.getTimestamp() != null ? event.getTimestamp() : LocalDateTime.now());
                journey.setKycStatus(event.getKycStatus());

                if (isApproved) {
                    // Update account analytics approvals
                    analytics.setTotalAccountsApproved(analytics.getTotalAccountsApproved() + 1);
                    // Check if journey is fully completed
                    if (journey.getFraudChecked() != null && journey.getNotificationSent() != null) {
                        journey.setFinalStatus(JourneyStatus.COMPLETED);
                        journey.setJourneyCompleted(LocalDateTime.now());
                        if (journey.getJourneyStarted() != null) {
                            journey.setTotalDurationMs(
                                    java.time.Duration.between(journey.getJourneyStarted(), journey.getJourneyCompleted()).toMillis()
                            );
                        }
                    }
                } else {
                    // KYC rejected: fail the journey
                    journey.setFinalStatus(JourneyStatus.FAILED);
                    journey.setJourneyCompleted(LocalDateTime.now());
                    if (journey.getJourneyStarted() != null) {
                        journey.setTotalDurationMs(
                                java.time.Duration.between(journey.getJourneyStarted(), journey.getJourneyCompleted()).toMillis()
                        );
                    }
                    analytics.setTotalAccountsRejected(analytics.getTotalAccountsRejected() + 1);
                }

                customerJourneyRepository.save(journey);
                accountAnalyticsRepository.save(analytics);
            });

            log.info("Processed KycCompletedEvent: accountId={}, kycStatus={}", event.getAccountId(), event.getKycStatus());

        } catch (Exception e) {
            log.error("Error processing KycCompletedEvent from topic {}: {}", record.topic(), e.getMessage(), e);
        }
    }

    /** Consumes fraud-checked events to update fraud detection counts, recalculate the average fraud score, and fail the journey when fraud is detected. */
    @Transactional
    @KafkaListener(topics = "pulsepay.account.fraud.checked", groupId = "analytics-svc-group",
            containerFactory = "kafkaListenerContainerFactory")
    public void onFraudChecked(ConsumerRecord<String, Object> record) {
        try {
            FraudCheckedEvent event = objectMapper.convertValue(record.value(), FraudCheckedEvent.class);
            log.debug("Received FraudCheckedEvent: eventId={}, accountId={}, fraudStatus={}", event.getEventId(), event.getAccountId(), event.getFraudStatus());

            // Idempotency check
            String redisKey = REDIS_PROCESSED_KEY_PREFIX + event.getEventId();
            Boolean alreadyProcessed = stringRedisTemplate.hasKey(redisKey);
            if (Boolean.TRUE.equals(alreadyProcessed)) {
                log.info("Event {} already processed, skipping", event.getEventId());
                return;
            }
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            // Update AccountAnalytics
            LocalDate today = LocalDate.now();
            AccountAnalytics analytics = accountAnalyticsRepository.findByDate(today)
                    .orElseGet(() -> AccountAnalytics.builder()
                            .analyticsId("analytics-" + today.toString())
                            .date(today)
                            .totalAccountsOpened(0L)
                            .totalAccountsApproved(0L)
                            .totalAccountsRejected(0L)
                            .totalDepositAmount(BigDecimal.ZERO)
                            .totalKycApproved(0L)
                            .totalKycRejected(0L)
                            .totalFraudDetected(0L)
                            .build());

            boolean isFraudulent = "FRAUDULENT".equalsIgnoreCase(event.getFraudStatus());
            if (isFraudulent) {
                analytics.setTotalFraudDetected(analytics.getTotalFraudDetected() + 1);
            }

            // Recalculate averageFraudScore using running average
            if (event.getFraudScore() != null) {
                long fraudCount = isFraudulent ? analytics.getTotalFraudDetected() : analytics.getTotalFraudDetected() + 1;
                // We use running average over all checked events, track using total KYC + fraud count approximation
                // Using a simple per-event running average tracker via current count
                long oldCount = fraudCount - 1;
                double oldAvg = analytics.getAverageFraudScore() != null ? analytics.getAverageFraudScore() : 0.0;
                double newAvg = oldCount > 0
                        ? (oldAvg * oldCount + event.getFraudScore()) / fraudCount
                        : event.getFraudScore();
                analytics.setAverageFraudScore(newAvg);
            }

            accountAnalyticsRepository.save(analytics);

            // Update CustomerJourney
            customerJourneyRepository.findByAccountId(event.getAccountId()).ifPresent(journey -> {
                journey.setFraudChecked(event.getTimestamp() != null ? event.getTimestamp() : LocalDateTime.now());
                journey.setFraudStatus(event.getFraudStatus());

                if (isFraudulent) {
                    journey.setFinalStatus(JourneyStatus.FAILED);
                    journey.setJourneyCompleted(LocalDateTime.now());
                    if (journey.getJourneyStarted() != null) {
                        journey.setTotalDurationMs(
                                java.time.Duration.between(journey.getJourneyStarted(), journey.getJourneyCompleted()).toMillis()
                        );
                    }
                }

                customerJourneyRepository.save(journey);
            });

            log.info("Processed FraudCheckedEvent: accountId={}, fraudStatus={}", event.getAccountId(), event.getFraudStatus());

        } catch (Exception e) {
            log.error("Error processing FraudCheckedEvent from topic {}: {}", record.topic(), e.getMessage(), e);
        }
    }

    /** Consumes notification-requested events to record the notification-sent timestamp and complete the customer journey when all steps are done. */
    @Transactional
    @KafkaListener(topics = "pulsepay.notification.requested", groupId = "analytics-svc-group",
            containerFactory = "kafkaListenerContainerFactory")
    public void onNotificationRequested(ConsumerRecord<String, Object> record) {
        try {
            NotificationRequestedEvent event = objectMapper.convertValue(record.value(), NotificationRequestedEvent.class);
            log.debug("Received NotificationRequestedEvent: eventId={}, accountId={}", event.getEventId(), event.getAccountId());

            // Idempotency check
            String redisKey = REDIS_PROCESSED_KEY_PREFIX + event.getEventId();
            Boolean alreadyProcessed = stringRedisTemplate.hasKey(redisKey);
            if (Boolean.TRUE.equals(alreadyProcessed)) {
                log.info("Event {} already processed, skipping", event.getEventId());
                return;
            }
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            // Update CustomerJourney: notification sent step
            customerJourneyRepository.findByAccountId(event.getAccountId()).ifPresent(journey -> {
                journey.setNotificationSent(event.getTimestamp() != null ? event.getTimestamp() : LocalDateTime.now());

                // Check if journey can now be completed
                if (journey.getFinalStatus() == JourneyStatus.IN_PROGRESS
                        && "APPROVED".equalsIgnoreCase(journey.getKycStatus())
                        && journey.getFraudChecked() != null
                        && !"FRAUDULENT".equalsIgnoreCase(journey.getFraudStatus())) {
                    journey.setFinalStatus(JourneyStatus.COMPLETED);
                    journey.setJourneyCompleted(LocalDateTime.now());
                    if (journey.getJourneyStarted() != null) {
                        journey.setTotalDurationMs(
                                java.time.Duration.between(journey.getJourneyStarted(), journey.getJourneyCompleted()).toMillis()
                        );
                    }
                }

                customerJourneyRepository.save(journey);
            });

            log.info("Processed NotificationRequestedEvent: accountId={}", event.getAccountId());

        } catch (Exception e) {
            log.error("Error processing NotificationRequestedEvent from topic {}: {}", record.topic(), e.getMessage(), e);
        }
    }

    // =========================================================================
    //  5. Customer events — CUSTOMER_REGISTERED, CUSTOMER_LOGIN
    // =========================================================================

    @Transactional
    @KafkaListener(
            topics = {KafkaTopics.CUSTOMER_REGISTERED, KafkaTopics.CUSTOMER_LOGIN},
            groupId = "analytics-svc-customer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    /** Consumes customer-registered and customer-login events to increment the respective daily counters in analytics. */
    public void consumeCustomerEvents(ConsumerRecord<String, Object> record) {
        String topic = record.topic();
        try {
            String eventId = extractGenericField(record.value(), "eventId");
            String redisKey = REDIS_PROCESSED_KEY_PREFIX + eventId;
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(redisKey))) {
                log.info("Event {} already processed, skipping", eventId);
                return;
            }
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            LocalDate today = LocalDate.now();
            AccountAnalytics analytics = getOrCreateAnalytics(today);

            if (KafkaTopics.CUSTOMER_REGISTERED.equals(topic)) {
                long current = analytics.getTotalCustomersRegistered() != null
                        ? analytics.getTotalCustomersRegistered() : 0L;
                analytics.setTotalCustomersRegistered(current + 1);
                log.info("CUSTOMER_REGISTERED: totalCustomersRegistered={}", current + 1);
            } else if (KafkaTopics.CUSTOMER_LOGIN.equals(topic)) {
                long current = analytics.getTotalLogins() != null
                        ? analytics.getTotalLogins() : 0L;
                analytics.setTotalLogins(current + 1);
                log.info("CUSTOMER_LOGIN: totalLogins={}", current + 1);
            }

            accountAnalyticsRepository.save(analytics);
        } catch (Exception e) {
            log.error("Error processing customer event from topic {}: {}", topic, e.getMessage(), e);
        }
    }

    // =========================================================================
    //  6. KYC detail events — KYC_INITIATED, KYC_MANUAL_REVIEW_REQUESTED
    // =========================================================================

    @Transactional
    @KafkaListener(
            topics = {KafkaTopics.KYC_INITIATED, KafkaTopics.KYC_MANUAL_REVIEW_REQUESTED},
            groupId = "analytics-svc-kyc-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    /** Consumes KYC-initiated and manual-review-requested events to update the corresponding KYC detail counters and customer journey timestamps. */
    public void consumeKycDetailEvents(ConsumerRecord<String, Object> record) {
        String topic = record.topic();
        try {
            String eventId = extractGenericField(record.value(), "eventId");
            String redisKey = REDIS_PROCESSED_KEY_PREFIX + eventId;
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(redisKey))) {
                log.info("Event {} already processed, skipping", eventId);
                return;
            }
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            LocalDate today = LocalDate.now();
            AccountAnalytics analytics = getOrCreateAnalytics(today);

            if (KafkaTopics.KYC_INITIATED.equals(topic)) {
                long current = analytics.getTotalKycInitiated() != null
                        ? analytics.getTotalKycInitiated() : 0L;
                analytics.setTotalKycInitiated(current + 1);

                // Update CustomerJourney if accountId is available in the payload
                String accountId = extractGenericField(record.value(), "accountId");
                if (accountId != null) {
                    customerJourneyRepository.findByAccountId(accountId).ifPresent(journey -> {
                        journey.setKycInitiated(LocalDateTime.now());
                        customerJourneyRepository.save(journey);
                    });
                }
                log.info("KYC_INITIATED: totalKycInitiated={}", current + 1);

            } else if (KafkaTopics.KYC_MANUAL_REVIEW_REQUESTED.equals(topic)) {
                long current = analytics.getTotalManualReviews() != null
                        ? analytics.getTotalManualReviews() : 0L;
                analytics.setTotalManualReviews(current + 1);
                log.info("KYC_MANUAL_REVIEW_REQUESTED: totalManualReviews={}", current + 1);
            }

            accountAnalyticsRepository.save(analytics);
        } catch (Exception e) {
            log.error("Error processing KYC detail event from topic {}: {}", topic, e.getMessage(), e);
        }
    }

    // =========================================================================
    //  7. Fraud detail events — FRAUD_ALERT_RAISED, FRAUD_CASE_CREATED
    // =========================================================================

    @Transactional
    @KafkaListener(
            topics = {KafkaTopics.FRAUD_ALERT_RAISED, KafkaTopics.FRAUD_CASE_CREATED},
            groupId = "analytics-svc-fraud-detail-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    /** Consumes fraud-alert-raised and fraud-case-created events to increment the respective fraud detail counters in analytics. */
    public void consumeFraudDetailEvents(ConsumerRecord<String, Object> record) {
        String topic = record.topic();
        try {
            String eventId = extractGenericField(record.value(), "eventId");
            String redisKey = REDIS_PROCESSED_KEY_PREFIX + eventId;
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(redisKey))) {
                log.info("Event {} already processed, skipping", eventId);
                return;
            }
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            LocalDate today = LocalDate.now();
            AccountAnalytics analytics = getOrCreateAnalytics(today);

            if (KafkaTopics.FRAUD_ALERT_RAISED.equals(topic)) {
                long current = analytics.getTotalFraudAlertsRaised() != null
                        ? analytics.getTotalFraudAlertsRaised() : 0L;
                analytics.setTotalFraudAlertsRaised(current + 1);
                log.info("FRAUD_ALERT_RAISED: totalFraudAlertsRaised={}", current + 1);
            } else if (KafkaTopics.FRAUD_CASE_CREATED.equals(topic)) {
                long current = analytics.getTotalFraudCasesCreated() != null
                        ? analytics.getTotalFraudCasesCreated() : 0L;
                analytics.setTotalFraudCasesCreated(current + 1);
                log.info("FRAUD_CASE_CREATED: totalFraudCasesCreated={}", current + 1);
            }

            accountAnalyticsRepository.save(analytics);
        } catch (Exception e) {
            log.error("Error processing fraud detail event from topic {}: {}", topic, e.getMessage(), e);
        }
    }

    // =========================================================================
    //  8. Notification result events — NOTIFICATION_DELIVERED, NOTIFICATION_FAILED
    // =========================================================================

    @Transactional
    @KafkaListener(
            topics = {KafkaTopics.NOTIFICATION_DELIVERED, KafkaTopics.NOTIFICATION_FAILED},
            groupId = "analytics-svc-notification-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    /** Consumes notification-delivered and notification-failed events to update sent/delivered/failed counters and recalculate the delivery rate. */
    public void consumeNotificationResultEvents(ConsumerRecord<String, Object> record) {
        String topic = record.topic();
        try {
            String eventId = extractGenericField(record.value(), "eventId");
            String redisKey = REDIS_PROCESSED_KEY_PREFIX + eventId;
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(redisKey))) {
                log.info("Event {} already processed, skipping", eventId);
                return;
            }
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            LocalDate today = LocalDate.now();
            AccountAnalytics analytics = getOrCreateAnalytics(today);

            // Every notification result counts as "sent" (attempted)
            long totalSent = (analytics.getTotalNotificationsSent() != null
                    ? analytics.getTotalNotificationsSent() : 0L) + 1;
            analytics.setTotalNotificationsSent(totalSent);

            if (KafkaTopics.NOTIFICATION_DELIVERED.equals(topic)) {
                long current = analytics.getTotalNotificationsDelivered() != null
                        ? analytics.getTotalNotificationsDelivered() : 0L;
                analytics.setTotalNotificationsDelivered(current + 1);
            } else if (KafkaTopics.NOTIFICATION_FAILED.equals(topic)) {
                long current = analytics.getTotalNotificationsFailed() != null
                        ? analytics.getTotalNotificationsFailed() : 0L;
                analytics.setTotalNotificationsFailed(current + 1);
            }

            // Recalculate delivery rate
            long delivered = analytics.getTotalNotificationsDelivered() != null
                    ? analytics.getTotalNotificationsDelivered() : 0L;
            double deliveryRate = totalSent > 0
                    ? (double) delivered / totalSent * 100.0 : 0.0;
            analytics.setNotificationDeliveryRate(deliveryRate);

            accountAnalyticsRepository.save(analytics);
            log.info("Notification result processed: topic={}, totalSent={}, deliveryRate={}%",
                    topic, totalSent, String.format("%.2f", deliveryRate));
        } catch (Exception e) {
            log.error("Error processing notification result event from topic {}: {}", topic, e.getMessage(), e);
        }
    }

    // =========================================================================
    //  9. User login and security events
    // =========================================================================

    @Transactional
    @KafkaListener(
            topics = {
                "${spring.kafka.topics.user.login-success:pulsepay.user.login.success}",
                "${spring.kafka.topics.user.login-failed:pulsepay.user.login.failed}",
                "${spring.kafka.topics.user.suspicious-activity:pulsepay.user.suspicious.activity}"
            },
            groupId = "analytics-svc-user-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    /** Consumes user login and suspicious-activity events to update daily counters. */
    public void consumeUserEvents(ConsumerRecord<String, Object> record) {
        String topic = record.topic();
        try {
            String eventId = extractGenericField(record.value(), "eventId");
            String eventType = extractGenericField(record.value(), "eventType");
            if (eventId == null || eventId.startsWith("unknown-")
                    || eventType == null || eventType.startsWith("unknown-")) {
                throw new IllegalArgumentException("User event is missing valid event metadata");
            }
            String redisKey = REDIS_PROCESSED_KEY_PREFIX + eventId;
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(redisKey))) {
                log.info("Event {} already processed, skipping", eventId);
                return;
            }

            LocalDate today = LocalDate.now();
            AccountAnalytics analytics = getOrCreateAnalytics(today);

            if ("USER_LOGIN_SUCCESS".equals(eventType)) {
                long current = analytics.getTotalLogins() != null
                        ? analytics.getTotalLogins() : 0L;
                analytics.setTotalLogins(current + 1);
            } else if ("USER_LOGIN_FAILED".equals(eventType)) {
                long current = analytics.getTotalLoginsFailed() != null
                        ? analytics.getTotalLoginsFailed() : 0L;
                analytics.setTotalLoginsFailed(current + 1);
            } else if ("USER_SUSPICIOUS_ACTIVITY".equals(eventType)) {
                long current = analytics.getTotalSuspiciousActivities() != null
                        ? analytics.getTotalSuspiciousActivities() : 0L;
                analytics.setTotalSuspiciousActivities(current + 1);
            } else {
                throw new IllegalArgumentException("Unsupported user event type: " + eventType);
            }

            // Recalculate login success rate
            long successes = analytics.getTotalLogins() != null ? analytics.getTotalLogins() : 0L;
            long failures  = analytics.getTotalLoginsFailed() != null ? analytics.getTotalLoginsFailed() : 0L;
            long totalAttempts = successes + failures;
            double successRate = totalAttempts > 0
                    ? (double) successes / totalAttempts * 100.0 : 0.0;
            analytics.setLoginSuccessRate(successRate);

            accountAnalyticsRepository.save(analytics);
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);
            log.info("User event processed: topic={}, loginSuccessRate={}%",
                    topic, String.format("%.2f", successRate));
        } catch (Exception e) {
            log.error("Error processing user event from topic {}: {}", topic, e.getMessage(), e);
            throw new IllegalStateException("Failed to process user event from topic " + topic, e);
        }
    }

    // =========================================================================
    //  10. Saga events — SAGA_ACCOUNT_OPENING_COMPLETED, SAGA_ACCOUNT_OPENING_FAILED
    // =========================================================================

    @Transactional
    @KafkaListener(
            topics = {
                KafkaTopics.SAGA_ACCOUNT_OPENING_COMPLETED,
                KafkaTopics.SAGA_ACCOUNT_OPENING_FAILED
            },
            groupId = "analytics-svc-saga-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    /** Consumes saga account-opening completed and failed events to finalise the customer journey and update the average account opening time. */
    public void consumeSagaEvents(ConsumerRecord<String, Object> record) {
        String topic = record.topic();
        try {
            String eventId = extractGenericField(record.value(), "eventId");
            String redisKey = REDIS_PROCESSED_KEY_PREFIX + eventId;
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(redisKey))) {
                log.info("Event {} already processed, skipping", eventId);
                return;
            }
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL_HOURS, TimeUnit.HOURS);

            String accountId = extractGenericField(record.value(), "accountId");
            LocalDate today = LocalDate.now();
            AccountAnalytics analytics = getOrCreateAnalytics(today);

            if (KafkaTopics.SAGA_ACCOUNT_OPENING_COMPLETED.equals(topic)) {
                // Mark journey as completed and calculate duration
                if (accountId != null) {
                    customerJourneyRepository.findByAccountId(accountId).ifPresent(journey -> {
                        LocalDateTime completedAt = LocalDateTime.now();
                        journey.setJourneyCompleted(completedAt);
                        journey.setFinalStatus(JourneyStatus.COMPLETED);
                        if (journey.getJourneyStarted() != null) {
                            long durationMs = java.time.Duration
                                    .between(journey.getJourneyStarted(), completedAt)
                                    .toMillis();
                            journey.setTotalDurationMs(durationMs);

                            // Running average for account opening time
                            long completedCount = accountAnalyticsRepository
                                    .findByDate(today)
                                    .map(a -> a.getTotalAccountsApproved() != null
                                            ? a.getTotalAccountsApproved() : 0L)
                                    .orElse(0L);
                            double currentAvg = analytics.getAverageAccountOpeningTimeMs() != null
                                    ? analytics.getAverageAccountOpeningTimeMs() : 0.0;
                            long newCount = completedCount + 1;
                            double newAvg = completedCount > 0
                                    ? (currentAvg * completedCount + durationMs) / newCount
                                    : (double) durationMs;
                            analytics.setAverageAccountOpeningTimeMs(newAvg);
                        }
                        customerJourneyRepository.save(journey);
                    });
                }
                log.info("SAGA_ACCOUNT_OPENING_COMPLETED: accountId={}", accountId);

            } else if (KafkaTopics.SAGA_ACCOUNT_OPENING_FAILED.equals(topic)) {
                if (accountId != null) {
                    customerJourneyRepository.findByAccountId(accountId).ifPresent(journey -> {
                        journey.setFinalStatus(JourneyStatus.FAILED);
                        journey.setJourneyCompleted(LocalDateTime.now());
                        if (journey.getJourneyStarted() != null) {
                            journey.setTotalDurationMs(java.time.Duration
                                    .between(journey.getJourneyStarted(), journey.getJourneyCompleted())
                                    .toMillis());
                        }
                        customerJourneyRepository.save(journey);
                    });
                }
                log.info("SAGA_ACCOUNT_OPENING_FAILED: accountId={}", accountId);
            }

            accountAnalyticsRepository.save(analytics);
        } catch (Exception e) {
            log.error("Error processing saga event from topic {}: {}", topic, e.getMessage(), e);
        }
    }

    // =========================================================================
    //  Shared helpers
    // =========================================================================

    /** Returns today's AccountAnalytics aggregate from the repository, creating and saving a zeroed record if none exists. */
    private AccountAnalytics getOrCreateAnalytics(LocalDate today) {
        return accountAnalyticsRepository.findByDate(today)
                .orElseGet(() -> AccountAnalytics.builder()
                        .analyticsId("analytics-" + today)
                        .date(today)
                        .totalAccountsOpened(0L)
                        .totalAccountsApproved(0L)
                        .totalAccountsRejected(0L)
                        .totalDepositAmount(BigDecimal.ZERO)
                        .totalKycApproved(0L)
                        .totalKycRejected(0L)
                        .totalFraudDetected(0L)
                        .build());
    }

    /** Extracts a named string field from a generic Jackson payload map; returns a unique fallback value when the field is missing or the payload is malformed. */
    @SuppressWarnings("unchecked")
    private String extractGenericField(Object payload, String fieldName) {
        if (payload == null) return "unknown-" + UUID.randomUUID();
        try {
            Map<String, Object> map = (payload instanceof Map)
                    ? (Map<String, Object>) payload
                    : objectMapper.convertValue(payload, new TypeReference<Map<String, Object>>() {});
            Object value = map.get(fieldName);
            return value != null ? value.toString() : null;
        } catch (Exception e) {
            log.debug("Could not extract field '{}' from payload: {}", fieldName, e.getMessage());
            return "unknown-" + UUID.randomUUID();
        }
    }

    /** Parses the JSON string of account-type counts into a mutable map, returning an empty map on null, blank, or malformed input. */
    private Map<String, Long> parseAccountsByType(String json) {
        if (json == null || json.isBlank()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Long>>() {});
        } catch (Exception e) {
            log.warn("Failed to parse accountsByType JSON: {}", json, e);
            return new HashMap<>();
        }
    }

    /** Serializes the account-type count map to a JSON string, returning an empty JSON object on serialization failure. */
    private String serializeAccountsByType(Map<String, Long> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            log.warn("Failed to serialize accountsByType map", e);
            return "{}";
        }
    }
}
