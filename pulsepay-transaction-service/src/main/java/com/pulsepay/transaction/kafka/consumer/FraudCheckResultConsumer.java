package com.pulsepay.transaction.kafka.consumer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.transaction.domain.entity.Transaction;
import com.pulsepay.transaction.domain.enums.TransactionStatus;
import com.pulsepay.transaction.event.TransactionFailedEvent;
import com.pulsepay.transaction.kafka.producer.TransactionEventPublisher;
import com.pulsepay.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Kafka consumer that processes fraud detection results and marks flagged transactions as FAILED.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FraudCheckResultConsumer {

    private final TransactionRepository transactionRepository;
    private final TransactionEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    /** Consumes fraud check result events and updates the transaction status to FAILED if flagged as fraudulent. */
    @KafkaListener(
        topics = "pulsepay.fraud.result",
        groupId = "pulsepay-transaction-service-group"
    )
    @Transactional
    public void onFraudCheckResult(
            @Payload String payload,
            @Header(KafkaHeaders.RECEIVED_KEY) String key) {
        try {
            log.info("Received fraud check result for transaction: {}", key);
            JsonNode result = objectMapper.readTree(payload);
            boolean fraudulent = result.path("fraudulent").asBoolean(false);

            if (!fraudulent) {
                log.debug("Transaction {} passed fraud check", key);
                return;
            }

            UUID transactionId = UUID.fromString(key);
            Optional<Transaction> optTx = transactionRepository.findById(transactionId);
            if (optTx.isEmpty()) {
                log.warn("Transaction {} not found for fraud result processing", key);
                return;
            }

            Transaction tx = optTx.get();
            if (tx.getStatus() == TransactionStatus.COMPLETED ||
                tx.getStatus() == TransactionStatus.FAILED ||
                tx.getStatus() == TransactionStatus.REVERSED) {
                log.warn("Transaction {} already in terminal state {}, skipping fraud result",
                        key, tx.getStatus());
                return;
            }

            String reason = result.path("reason").asText("Flagged by fraud detection service");
            tx.setStatus(TransactionStatus.FAILED);
            tx.setFailureReason(reason);
            transactionRepository.save(tx);

            eventPublisher.publishTransactionFailed(new TransactionFailedEvent(
                    tx.getId(),
                    tx.getReferenceNumber(),
                    tx.getSourceAccountId(),
                    tx.getAmount(),
                    tx.getType(),
                    reason,
                    tx.getCorrelationId(),
                    Instant.now()
            ));

            log.warn("Transaction {} flagged as fraudulent and set to FAILED", key);

        } catch (Exception e) {
            log.error("Error processing fraud check result for transaction {}: {}", key, e.getMessage(), e);
        }
    }
}
