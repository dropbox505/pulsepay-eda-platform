package com.pulsepay.audit.kafka.consumer;

import com.pulsepay.audit.model.AuditLog;
import com.pulsepay.audit.service.AuditApplicationService;
import com.pulsepay.audit.service.ChecksumService;
import com.pulsepay.events.config.KafkaTopics;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Kafka consumer that processes events from all 32 primary topics and writes an immutable audit log entry for each one.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditEventConsumer {

    private static final String REDIS_IDEMPOTENCY_PREFIX = "audit:processed:";
    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    private final AuditApplicationService auditApplicationService;
    private final ChecksumService checksumService;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    // =========================================================================
    //  1. Account events (5 topics)
    // =========================================================================

    /** Consumes account domain events (opened, status changed, closed, suspended, balance updated) and persists an audit entry. */
    @KafkaListener(
            topics = {
                KafkaTopics.ACCOUNT_OPENED,
                KafkaTopics.ACCOUNT_STATUS_CHANGED,
                KafkaTopics.ACCOUNT_CLOSED,
                KafkaTopics.ACCOUNT_SUSPENDED,
                KafkaTopics.ACCOUNT_BALANCE_UPDATED
            },
            groupId = "audit-svc-account-group",
            containerFactory = "auditKafkaListenerContainerFactory"
    )
    public void consumeAccountEvents(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        processAuditRecord(record, "ACCOUNT", ack);
    }

    // =========================================================================
    //  2. Customer events (4 topics)
    // =========================================================================

    /** Consumes customer domain events (registered, profile updated, login, OTP sent) and persists an audit entry. */
    @KafkaListener(
            topics = {
                KafkaTopics.CUSTOMER_REGISTERED,
                KafkaTopics.CUSTOMER_PROFILE_UPDATED,
                KafkaTopics.CUSTOMER_LOGIN,
                KafkaTopics.CUSTOMER_OTP_SENT
            },
            groupId = "audit-svc-customer-group",
            containerFactory = "auditKafkaListenerContainerFactory"
    )
    public void consumeCustomerEvents(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        processAuditRecord(record, "CUSTOMER", ack);
    }

    // =========================================================================
    //  3. KYC events (4 topics)
    // =========================================================================

    /** Consumes KYC domain events (initiated, completed, document uploaded, manual review) and persists an audit entry. */
    @KafkaListener(
            topics = {
                KafkaTopics.KYC_INITIATED,
                KafkaTopics.ACCOUNT_KYC_COMPLETED,
                KafkaTopics.KYC_DOCUMENT_UPLOADED,
                KafkaTopics.KYC_MANUAL_REVIEW_REQUESTED
            },
            groupId = "audit-svc-kyc-group",
            containerFactory = "auditKafkaListenerContainerFactory"
    )
    public void consumeKycEvents(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        processAuditRecord(record, "KYC", ack);
    }

    // =========================================================================
    //  4. Fraud events (3 topics)
    // =========================================================================

    /** Consumes fraud domain events (fraud checked, alert raised, case created) and persists an audit entry. */
    @KafkaListener(
            topics = {
                KafkaTopics.ACCOUNT_FRAUD_CHECKED,
                KafkaTopics.FRAUD_ALERT_RAISED,
                KafkaTopics.FRAUD_CASE_CREATED
            },
            groupId = "audit-svc-fraud-group",
            containerFactory = "auditKafkaListenerContainerFactory"
    )
    public void consumeFraudEvents(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        processAuditRecord(record, "FRAUD", ack);
    }

    // =========================================================================
    //  5. Transaction events (4 topics)
    // =========================================================================

    /** Consumes transaction domain events (initiated, completed, failed, reversed) and persists an audit entry. */
    @KafkaListener(
            topics = {
                KafkaTopics.TRANSACTION_INITIATED,
                KafkaTopics.TRANSACTION_COMPLETED,
                KafkaTopics.TRANSACTION_FAILED,
                KafkaTopics.TRANSACTION_REVERSED
            },
            groupId = "audit-svc-transaction-group",
            containerFactory = "auditKafkaListenerContainerFactory"
    )
    public void consumeTransactionEvents(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        processAuditRecord(record, "TRANSACTION", ack);
    }

    // =========================================================================
    //  6. Notification events (3 topics)
    // =========================================================================

    /** Consumes notification domain events (requested, delivered, failed) and persists an audit entry. */
    @KafkaListener(
            topics = {
                KafkaTopics.NOTIFICATION_REQUESTED,
                KafkaTopics.NOTIFICATION_DELIVERED,
                KafkaTopics.NOTIFICATION_FAILED
            },
            groupId = "audit-svc-notification-group",
            containerFactory = "auditKafkaListenerContainerFactory"
    )
    public void consumeNotificationEvents(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        processAuditRecord(record, "NOTIFICATION", ack);
    }

    // =========================================================================
    //  7. User events
    // =========================================================================

    /** Consumes user-domain events and persists an audit entry. */
    @KafkaListener(
            topics = {
                KafkaTopics.USER_REGISTERED,
                KafkaTopics.USER_UPDATED,
                KafkaTopics.USER_LOGIN_SUCCESS,
                KafkaTopics.USER_LOGIN_FAILED,
                KafkaTopics.USER_SUSPICIOUS_ACTIVITY,
                KafkaTopics.USER_LOGOUT,
                KafkaTopics.USER_PASSWORD_RESET_REQUESTED
            },
            groupId = "audit-svc-user-group",
            containerFactory = "auditKafkaListenerContainerFactory"
    )
    public void consumeUserEvents(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        processAuditRecord(record, "USER", ack);
    }

    /** Drains the pre-migration shared user topic with its existing consumer group. */
    @KafkaListener(
            topics = KafkaTopics.LEGACY_USER_EVENTS,
            groupId = "audit-svc-auth-group",
            containerFactory = "auditKafkaListenerContainerFactory"
    )
    public void consumeLegacyUserEvents(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        processAuditRecord(record, "USER", ack);
    }

    // =========================================================================
    //  8. Saga events (2 topics)
    // =========================================================================

    /** Consumes saga orchestration events (account opening completed, account opening failed) and persists an audit entry. */
    @KafkaListener(
            topics = {
                KafkaTopics.SAGA_ACCOUNT_OPENING_COMPLETED,
                KafkaTopics.SAGA_ACCOUNT_OPENING_FAILED
            },
            groupId = "audit-svc-saga-group",
            containerFactory = "auditKafkaListenerContainerFactory"
    )
    public void consumeSagaEvents(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        processAuditRecord(record, "SAGA", ack);
    }

    // =========================================================================
    //  Core processing logic
    // =========================================================================

    /**
     * Central audit-record processor shared by all 9 listener methods.
     *
     * <ol>
     *   <li>Extract {@code eventId} from the payload map.</li>
     *   <li>Idempotency check in Redis (key = {@code audit:processed:<topic>:<eventId>}).</li>
     *   <li>Build an {@link AuditLog} with SHA-256 checksum.</li>
     *   <li>Persist via {@link AuditApplicationService}.</li>
     *   <li>Mark event as processed in Redis (24-hour TTL).</li>
     *   <li>Manually acknowledge the Kafka offset.</li>
     * </ol>
     *
     * <p>On any exception the method logs the error and returns <strong>without</strong>
     * acknowledging the offset, allowing the configured error handler to retry and
     * ultimately route the record to the dead-letter topic.
     *
     * @param record        the raw Kafka consumer record
     * @param aggregateType logical domain grouping (e.g. "ACCOUNT", "CUSTOMER")
     * @param ack           Spring Kafka manual acknowledgment handle
     */
    private void processAuditRecord(ConsumerRecord<String, Object> record,
                                    String aggregateType,
                                    Acknowledgment ack) {
        String topic = record.topic();
        Object payload = record.value();

        try {
            // 1. Extract eventId
            String eventId = extractField(payload, "eventId");
            if (eventId == null) {
                if (topic.startsWith("pulsepay.user.")) {
                    throw new IllegalArgumentException("User event is missing its eventId");
                }
                eventId = UUID.randomUUID().toString();
            }

            // 2. Redis idempotency check
            String redisKey = REDIS_IDEMPOTENCY_PREFIX + topic + ":" + eventId;
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(redisKey))) {
                log.info("Duplicate event skipped: topic={}, eventId={}, partition={}, offset={}",
                        topic, eventId, record.partition(), record.offset());
                ack.acknowledge();
                return;
            }

            // 3. Build AuditLog
            String auditId = UUID.randomUUID().toString();
            String newValue = toJson(payload);
            LocalDateTime eventTimestamp = LocalDateTime.now();
            String aggregateId = record.key(); // Kafka message key carries the domain ID
            String correlationId = extractField(payload, "correlationId");
            String eventType = toEventType(topic);

            String checksum = checksumService.calculateChecksum(
                    auditId,
                    eventType,
                    aggregateId != null ? aggregateId : "unknown",
                    newValue,
                    eventTimestamp.toString()
            );

            AuditLog auditLog = AuditLog.builder()
                    .auditId(auditId)
                    .eventType(eventType)
                    .aggregateType(aggregateType)
                    .aggregateId(aggregateId)
                    .action(deriveAction(topic, payload))
                    .actorType(deriveActorType(topic))
                    .newValue(newValue)
                    .correlationId(correlationId)
                    .kafkaTopic(topic)
                    .kafkaPartition(record.partition())
                    .kafkaOffset(record.offset())
                    .eventTimestamp(eventTimestamp)
                    .checksum(checksum)
                    .build();

            // 4. Persist
            auditApplicationService.createAuditLog(auditLog);

            // 5. Mark in Redis
            stringRedisTemplate.opsForValue().set(redisKey, "1", IDEMPOTENCY_TTL);

            // 6. Acknowledge
            ack.acknowledge();
            log.info("Audit record saved: auditId={}, eventType={}, aggregateType={}, partition={}, offset={}",
                    auditId, eventType, aggregateType, record.partition(), record.offset());

        } catch (Exception e) {
            log.error("Failed to process audit record: topic={}, partition={}, offset={}, error={}",
                    topic, record.partition(), record.offset(), e.getMessage(), e);
            throw new RuntimeException("Failed to process audit record", e);
        }
    }

    // =========================================================================
    //  Helper: derive action verb from topic name
    // =========================================================================

    /**
     * Maps a Kafka topic name to a short, human-readable action string stored
     * in the audit log's {@code action} column.
     */
    private String deriveAction(String topic) {
        if (topic.equals("pulsepay.user.updated"))        return "UPDATED";
        if (topic.endsWith(".logout"))                 return "LOGOUT";
        if (topic.endsWith(".password.reset.requested")) return "PASSWORD_RESET_REQUESTED";
        if (topic.contains(".login.success"))           return "LOGIN_SUCCESS";
        if (topic.contains(".login.failed"))             return "LOGIN_FAILED";
        if (topic.contains(".suspicious.activity"))      return "SUSPICIOUS_ACTIVITY";
        if (topic.contains(".opened"))               return "OPENED";
        if (topic.contains(".status.changed"))       return "STATUS_CHANGED";
        if (topic.contains(".closed"))               return "CLOSED";
        if (topic.contains(".suspended"))            return "SUSPENDED";
        if (topic.contains(".balance.updated"))      return "BALANCE_UPDATED";
        if (topic.contains(".registered"))           return "REGISTERED";
        if (topic.contains(".profile.updated"))      return "PROFILE_UPDATED";
        if (topic.contains(".login"))             return "LOGIN";
        if (topic.contains(".otp.sent"))             return "OTP_SENT";
        if (topic.contains(".kyc.initiated") || topic.contains("kyc.initiated")) return "KYC_INITIATED";
        if (topic.contains(".kyc.completed"))        return "KYC_COMPLETED";
        if (topic.contains(".document.uploaded"))    return "DOCUMENT_UPLOADED";
        if (topic.contains(".manual.review"))        return "MANUAL_REVIEW_REQUESTED";
        if (topic.contains(".fraud.checked"))        return "FRAUD_CHECKED";
        if (topic.contains(".alert.raised"))         return "ALERT_RAISED";
        if (topic.contains(".case.created"))         return "CASE_CREATED";
        if (topic.contains(".initiated"))            return "INITIATED";
        if (topic.contains(".completed"))            return "COMPLETED";
        if (topic.contains(".failed"))               return "FAILED";
        if (topic.contains(".reversed"))             return "REVERSED";
        if (topic.contains(".requested"))            return "REQUESTED";
        if (topic.contains(".delivered"))            return "DELIVERED";
        return "EVENT";
    }

    private String deriveAction(String topic, Object payload) {
        if ("user.events".equals(topic) && payload instanceof Map<?, ?> map) {
            Object eventType = map.get("eventType");
            if (eventType instanceof String type) {
                if (type.contains("LOGIN_SUCCESS")) return "LOGIN_SUCCESS";
                if (type.contains("LOGIN_FAILED")) return "LOGIN_FAILED";
                if (type.contains("SUSPICIOUS_ACTIVITY")) return "SUSPICIOUS_ACTIVITY";
                if (type.contains("LOGOUT")) return "LOGOUT";
                if (type.contains("PASSWORD_RESET")) return "PASSWORD_RESET_REQUESTED";
                if (type.contains("REGISTERED")) return "REGISTERED";
            }
            if (map.containsKey("logoutMethod")) return "LOGOUT";
            if (map.containsKey("resetUrl")) return "PASSWORD_RESET_REQUESTED";
            if (map.containsKey("registeredAt")) return "REGISTERED";
            if (map.containsKey("loginAt")) return "LOGIN_SUCCESS";
            if (map.containsKey("reason")) {
                Object reason = map.get("reason");
                return reason instanceof String reasonText && reasonText.contains("SUSPENDED")
                        ? "SUSPICIOUS_ACTIVITY" : "LOGIN_FAILED";
            }
            if (map.containsKey("loginMethod")) return "LOGIN_SUCCESS";
        }
        return deriveAction(topic);
    }

    // =========================================================================
    //  Helper: derive actor type from topic name
    // =========================================================================

    /**
     * Determines whether the event was initiated by an end-customer or by an
     * internal system/service.
     */
    private String deriveActorType(String topic) {
        // Customer-initiated events
        if (topic.startsWith("pulsepay.account.opened"))  return "CUSTOMER";
        if (topic.startsWith("pulsepay.customer."))       return "CUSTOMER";
        if (topic.startsWith("pulsepay.transaction."))    return "CUSTOMER";
        if (topic.startsWith("pulsepay.user.") || "user.events".equals(topic)) return "CUSTOMER";
        // System/service-generated events
        return "SYSTEM";
    }

    // =========================================================================
    //  Utility methods
    // =========================================================================

    /**
     * Converts a topic name like {@code pulsepay.account.status.changed} to
     * the event-type string {@code ACCOUNT_STATUS_CHANGED}.
     */
    private String toEventType(String topic) {
        return topic.replace("pulsepay.", "").toUpperCase().replace('.', '_');
    }

    /**
     * Extracts a named String field from a generic event payload.
     * Handles both {@code Map<String,Object>} payloads (Jackson deserialized
     * as {@code LinkedHashMap}) and arbitrary POJOs by converting via Jackson.
     * Returns {@code null} if the field is absent. Conversion failures propagate to the retry handler.
     */
    @SuppressWarnings("unchecked")
    private String extractField(Object payload, String fieldName) {
        if (payload == null) return null;
        Map<String, Object> map;
        if (payload instanceof Map) {
            map = (Map<String, Object>) payload;
        } else {
            map = objectMapper.convertValue(payload, new TypeReference<Map<String, Object>>() {});
        }
        Object value = map.get(fieldName);
        return value != null ? value.toString() : null;
    }

    /** Serializes the event payload or fails processing so the Kafka error handler can retry it. */
    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize event payload to JSON", e);
        }
    }
}
