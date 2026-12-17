package com.pulsepay.kyc.kafka.producer;

import com.pulsepay.events.config.KafkaTopics;
import com.pulsepay.kyc.entity.KycRecord;
import com.pulsepay.kyc.events.KycDocumentUploadedEvent;
import com.pulsepay.kyc.events.KycInitiatedEvent;
import com.pulsepay.kyc.events.KycManualReviewRequestedEvent;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
@Slf4j
public class KycEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String KYC_COMPLETED_TOPIC = "pulsepay.account.kyc.completed";

    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, Object>> publishKycCompleted(KycRecord kycRecord) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId", java.util.UUID.randomUUID().toString());
        event.put("eventType", "AccountKycCompleted");
        event.put("kycId", kycRecord.getKycId());
        event.put("accountId", kycRecord.getAccountId());
        event.put("customerId", kycRecord.getCustomerId());
        event.put("kycStatus", kycRecord.getKycStatus().name());
        event.put("riskScore", kycRecord.getRiskScore());
        event.put("rejectionReason", kycRecord.getRejectionReason());
        event.put("timestamp", Instant.now().toString());

        CompletableFuture<SendResult<String, Object>> future =
                kafkaTemplate.send(KYC_COMPLETED_TOPIC, kycRecord.getAccountId(), event);

        return future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish KycCompletedEvent for accountId: {}, kycId: {}",
                        kycRecord.getAccountId(), kycRecord.getKycId(), ex);
            } else {
                log.info("Published KycCompletedEvent for accountId: {}, kycId: {}, topic: {}, partition: {}, offset: {}",
                        kycRecord.getAccountId(), kycRecord.getKycId(),
                        result.getRecordMetadata().topic(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
    }

    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, Object>> publishKycInitiatedEvent(KycInitiatedEvent event) {
        return kafkaTemplate.send(KafkaTopics.KYC_INITIATED, event.kycId(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish KycInitiatedEvent for kycId: {}", event.kycId(), ex);
                    } else {
                        log.info("Published KycInitiatedEvent for kycId: {}, accountId: {}",
                                event.kycId(), event.accountId());
                    }
                });
    }

    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, Object>> publishKycDocumentUploadedEvent(KycDocumentUploadedEvent event) {
        return kafkaTemplate.send(KafkaTopics.KYC_DOCUMENT_UPLOADED, event.kycId(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish KycDocumentUploadedEvent for kycId: {}", event.kycId(), ex);
                    } else {
                        log.info("Published KycDocumentUploadedEvent for kycId: {}, documentType: {}",
                                event.kycId(), event.documentType());
                    }
                });
    }

    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, Object>> publishKycManualReviewRequestedEvent(KycManualReviewRequestedEvent event) {
        return kafkaTemplate.send(KafkaTopics.KYC_MANUAL_REVIEW_REQUESTED, event.kycId(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish KycManualReviewRequestedEvent for kycId: {}", event.kycId(), ex);
                    } else {
                        log.info("Published KycManualReviewRequestedEvent for kycId: {}, priority: {}",
                                event.kycId(), event.priority());
                    }
                });
    }
}
