package com.pulsepay.kyc.infrastructure.adapter.in.messaging;

import com.pulsepay.kyc.application.service.KycApplicationService;
import com.pulsepay.kyc.domain.model.KycRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Map;

/**
 * Kafka consumer listening for account-opened events and triggering KYC initiation with idempotency protection via Redis.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AccountOpenedConsumer {

    private final KycApplicationService kycApplicationService;
    private final RedisTemplate<String, String> redisTemplate;

    private static final String IDEMPOTENCY_KEY_PREFIX = "kyc:processed:event:";
    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    /** Consumes an AccountOpened event, checks idempotency via Redis, and initiates KYC verification. */
    @KafkaListener(
            topics = "pulsepay.account.opened",
            groupId = "kyc-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleAccountOpened(ConsumerRecord<String, Object> record,
                                     Acknowledgment acknowledgment) {
        String eventId = record.key();
        log.info("Received AccountOpenedEvent with key: {}, partition: {}, offset: {}",
                eventId, record.partition(), record.offset());

        try {
            // Idempotency check
            String idempotencyKey = IDEMPOTENCY_KEY_PREFIX + eventId;
            Boolean alreadyProcessed = redisTemplate.hasKey(idempotencyKey);

            if (Boolean.TRUE.equals(alreadyProcessed)) {
                log.warn("Event {} already processed, skipping", eventId);
                acknowledgment.acknowledge();
                return;
            }

            Object eventValue = record.value();
            processAccountOpenedEvent(eventId, eventValue);

            // Mark as processed
            redisTemplate.opsForValue().set(idempotencyKey, "processed", IDEMPOTENCY_TTL);
            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("Error processing AccountOpenedEvent with key: {}", eventId, e);
            // Don't acknowledge - will be retried or sent to DLT
            throw e;
        }
    }

    /** Extracts account fields from the event payload and delegates to the KYC application service to initiate verification. */
    private void processAccountOpenedEvent(String eventId, Object event) {
        log.info("Processing AccountOpenedEvent: {}", eventId);

        // Extract fields from Avro event or generic record
        String accountId;
        String customerId;
        String customerName;
        String email;

        if (event instanceof org.apache.avro.generic.GenericRecord genericRecord) {
            accountId = getString(genericRecord, "accountId");
            customerId = getString(genericRecord, "customerId");
            customerName = getString(genericRecord, "customerName");
            email = getString(genericRecord, "email");
        } else if (event instanceof Map<?, ?> rawMap) {
            @SuppressWarnings("unchecked")
            Map<Object, Object> map = (Map<Object, Object>) rawMap;
            accountId = String.valueOf(map.getOrDefault("accountId", eventId));
            customerId = String.valueOf(map.getOrDefault("customerId", "UNKNOWN"));
            customerName = String.valueOf(map.getOrDefault("customerName", "Unknown Customer"));
            email = String.valueOf(map.getOrDefault("email", ""));
        } else {
            log.warn("Unknown event type: {}, using eventId as accountId", event.getClass().getName());
            accountId = eventId;
            customerId = "UNKNOWN";
            customerName = "Unknown Customer";
            email = "";
        }

        KycRecord kycRecord = kycApplicationService.initiateKyc(accountId, customerId, customerName, email);
        log.info("KYC initiated with kycId: {} for accountId: {}", kycRecord.getKycId(), accountId);

        // Trigger async verification
        kycApplicationService.performVerification(kycRecord.getKycId());
    }

    /** Retrieves a string field value from an Avro GenericRecord, returning an empty string if null. */
    private String getString(org.apache.avro.generic.GenericRecord record, String field) {
        Object value = record.get(field);
        return value != null ? value.toString() : "";
    }

    /** Consumes messages from the Dead Letter Topic for the account-opened topic and logs them as errors. */
    @KafkaListener(
            topics = "pulsepay.account.opened.DLT",
            groupId = "kyc-service-dlt-group"
    )
    public void handleDlt(ConsumerRecord<String, Object> record) {
        log.error("DLT message received for topic pulsepay.account.opened - key: {}, partition: {}, offset: {}",
                record.key(), record.partition(), record.offset());
    }
}
