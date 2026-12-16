package com.pulsepay.fraud.kafka.consumer;

import com.pulsepay.fraud.entity.FraudRecord;
import com.pulsepay.fraud.entity.ProcessedEvent;
import com.pulsepay.fraud.repository.ProcessedEventRepository;
import com.pulsepay.fraud.service.FraudApplicationService;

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
import java.time.LocalDateTime;

/**
 * Kafka consumer that listens for AccountOpened events and triggers fraud evaluation with idempotency protection via Redis.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AccountOpenedConsumer {

    private final FraudApplicationService fraudApplicationService;
    private final RedisTemplate<String, String> redisTemplate;
    private final ProcessedEventRepository processedEventRepository;

    private static final String IDEMPOTENCY_KEY_PREFIX = "fraud:processed:event:";
    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    /** Consumes AccountOpened events from Kafka, applies idempotency checks, and delegates to fraud evaluation. */
    @KafkaListener(
            topics = "pulsepay.account.opened",
            groupId = "fraud-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleAccountOpened(ConsumerRecord<String, Object> record,
                                     Acknowledgment acknowledgment) {
        String eventId = record.key();
        log.info("Received AccountOpenedEvent with key: {}, partition: {}, offset: {}",
                eventId, record.partition(), record.offset());

        try {
            if (processedEventRepository.findByConsumerAndEventId(
                    "fraud-account-opened-consumer", eventId).isPresent()) {
                log.warn("Event {} already processed by fraud service, skipping", eventId);
                acknowledgment.acknowledge();
                return;
            }

            Object eventValue = record.value();
            processFraudEvaluation(eventId, eventValue);

            processedEventRepository.save(ProcessedEvent.builder()
                    .consumer("fraud-account-opened-consumer")
                    .eventId(eventId)
                    .processedAt(LocalDateTime.now())
                    .build());
            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("Error processing AccountOpenedEvent in fraud service with key: {}", eventId, e);
            throw e;
        }
    }

    /** Extracts account fields from Avro or Map event payloads and invokes the fraud evaluation service. */
    private void processFraudEvaluation(String eventId, Object event) {
        log.info("Running fraud evaluation for event: {}", eventId);

        String accountId;
        String customerId;
        Double initialDeposit;
        String email;

        if (event instanceof org.apache.avro.generic.GenericRecord genericRecord) {
            accountId = getString(genericRecord, "accountId");
            customerId = getString(genericRecord, "customerId");
            String depositStr = getString(genericRecord, "initialDeposit");
            initialDeposit = depositStr.isEmpty() ? 0.0 : Double.parseDouble(depositStr);
            email = getString(genericRecord, "email");
        } else if (event instanceof Map<?, ?> rawMap) {
            @SuppressWarnings("unchecked")
            Map<Object, Object> map = (Map<Object, Object>) rawMap;
            accountId = String.valueOf(map.getOrDefault("accountId", eventId));
            customerId = String.valueOf(map.getOrDefault("customerId", "UNKNOWN"));
            Object depositObj = map.get("initialDeposit");
            initialDeposit = depositObj != null ? Double.parseDouble(depositObj.toString()) : 0.0;
            email = String.valueOf(map.getOrDefault("email", ""));
        } else {
            accountId = eventId;
            customerId = "UNKNOWN";
            initialDeposit = 0.0;
            email = "";
        }

        FraudRecord fraudRecord = fraudApplicationService.evaluateFraud(
                accountId, customerId, initialDeposit, email);
        log.info("Fraud evaluation complete: fraudId={}, status={}, score={}",
                fraudRecord.getFraudId(), fraudRecord.getFraudStatus(), fraudRecord.getFraudScore());
    }

    /** Safely retrieves a string field from an Avro GenericRecord, returning empty string if absent or on error. */
    private String getString(org.apache.avro.generic.GenericRecord record, String field) {
        try {
            Object value = record.get(field);
            return value != null ? value.toString() : "";
        } catch (Exception e) {
            return "";
        }
    }

    /** Consumes messages from the Dead Letter Topic for unprocessable AccountOpened events and logs them. */
    @KafkaListener(
            topics = "pulsepay.account.opened.DLT",
            groupId = "fraud-service-dlt-group"
    )
    public void handleDlt(ConsumerRecord<String, Object> record) {
        log.error("DLT message in fraud service for pulsepay.account.opened - key: {}, partition: {}, offset: {}",
                record.key(), record.partition(), record.offset());
    }
}
