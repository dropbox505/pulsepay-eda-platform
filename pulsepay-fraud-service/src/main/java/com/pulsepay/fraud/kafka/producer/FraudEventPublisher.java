package com.pulsepay.fraud.kafka.producer;

import com.pulsepay.events.config.KafkaTopics;
import com.pulsepay.fraud.entity.FraudRecord;
import com.pulsepay.fraud.events.FraudAlertRaisedEvent;
import com.pulsepay.fraud.events.FraudCaseCreatedEvent;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
@Slf4j
public class FraudEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String FRAUD_CHECKED_TOPIC = "pulsepay.account.fraud.checked";

    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, Object>> publishFraudChecked(FraudRecord fraudRecord) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId", UUID.randomUUID().toString());
        event.put("eventType", "AccountFraudChecked");
        event.put("fraudId", fraudRecord.getFraudId());
        event.put("accountId", fraudRecord.getAccountId());
        event.put("customerId", fraudRecord.getCustomerId());
        event.put("fraudStatus", fraudRecord.getFraudStatus().name());
        event.put("fraudScore", fraudRecord.getFraudScore());
        event.put("riskFactors", fraudRecord.getRiskFactors());
        event.put("timestamp", Instant.now().toString());

        CompletableFuture<SendResult<String, Object>> future =
                kafkaTemplate.send(FRAUD_CHECKED_TOPIC, fraudRecord.getAccountId(), event);

        return future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish FraudCheckedEvent for accountId: {}, fraudId: {}",
                        fraudRecord.getAccountId(), fraudRecord.getFraudId(), ex);
            } else {
                log.info("Published FraudCheckedEvent for accountId: {}, fraudId: {}, topic: {}, partition: {}, offset: {}",
                        fraudRecord.getAccountId(), fraudRecord.getFraudId(),
                        result.getRecordMetadata().topic(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
    }

    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, Object>> publishFraudAlertRaisedEvent(FraudAlertRaisedEvent event) {
        return kafkaTemplate.send(KafkaTopics.FRAUD_ALERT_RAISED, event.accountId(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish FraudAlertRaisedEvent for accountId: {}, fraudAlertId: {}",
                                event.accountId(), event.fraudAlertId(), ex);
                    } else {
                        log.info("Published FraudAlertRaisedEvent for accountId: {}, severity: {}",
                                event.accountId(), event.severity());
                    }
                });
    }

    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, Object>> publishFraudCaseCreatedEvent(FraudCaseCreatedEvent event) {
        return kafkaTemplate.send(KafkaTopics.FRAUD_CASE_CREATED, event.accountId(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish FraudCaseCreatedEvent for accountId: {}, fraudCaseId: {}",
                                event.accountId(), event.fraudCaseId(), ex);
                    } else {
                        log.info("Published FraudCaseCreatedEvent for accountId: {}, caseStatus: {}",
                                event.accountId(), event.caseStatus());
                    }
                });
    }
}
