package com.pulsepay.transaction.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.transaction.client.AccountServiceClient;
import com.pulsepay.transaction.client.BalanceUpdateRequest;
import com.pulsepay.transaction.dto.BulkTransferRequest;
import com.pulsepay.transaction.dto.TransactionRequest;
import com.pulsepay.transaction.dto.TransactionResponse;
import com.pulsepay.transaction.entity.OutboxEvent;
import com.pulsepay.transaction.entity.Transaction;
import com.pulsepay.transaction.enums.TransactionStatus;
import com.pulsepay.transaction.enums.TransactionType;
import com.pulsepay.transaction.event.TransactionCompletedEvent;
import com.pulsepay.transaction.event.TransactionFailedEvent;
import com.pulsepay.transaction.event.TransactionInitiatedEvent;
import com.pulsepay.transaction.event.TransactionReversedEvent;
import com.pulsepay.transaction.exception.InvalidTransactionStateException;
import com.pulsepay.transaction.exception.TransactionNotFoundException;
import com.pulsepay.transaction.kafka.producer.TransactionEventPublisher;
import com.pulsepay.transaction.mapper.TransactionMapper;
import com.pulsepay.transaction.repository.OutboxEventRepository;
import com.pulsepay.transaction.repository.TransactionRepository;
import com.pulsepay.transaction.service.IdempotencyService;
import com.pulsepay.transaction.service.TransactionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Primary implementation of TransactionService handling the full transaction lifecycle with idempotency and event publishing.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository transactionRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final IdempotencyService idempotencyService;
    private final TransactionEventPublisher eventPublisher;
    private final TransactionMapper transactionMapper;
    private final AccountServiceClient accountServiceClient;
    private final ObjectMapper objectMapper;

    /** Initiates a transaction with idempotency check, persists it, and delegates to account service for balance updates. */
    @Override
    @Transactional
    public TransactionResponse initiateTransaction(TransactionRequest request) {
        // 1. Idempotency check
        Optional<UUID> cachedExisting = idempotencyService.getExistingTransaction(request.getIdempotencyKey());
        Optional<UUID> persistedExisting = cachedExisting.isPresent()
                ? cachedExisting
                : transactionRepository.findByIdempotencyKey(request.getIdempotencyKey())
                        .map(Transaction::getId);
        if (persistedExisting.isPresent()) {
            final UUID existingId = persistedExisting.get();
            log.info("Idempotent request detected, returning existing transaction: {}", existingId);
            return transactionRepository.findById(existingId)
                    .map(transactionMapper::toResponse)
                    .orElseThrow(() -> new TransactionNotFoundException(
                            "Idempotency record exists but transaction not found: " + existingId));
        }

        // 2. Build and persist transaction
        Transaction tx = Transaction.builder()
                .idempotencyKey(request.getIdempotencyKey())
                .sourceAccountId(request.getSourceAccountId())
                .targetAccountId(request.getTargetAccountId())
                .sourceAccountNumber(request.getSourceAccountNumber())
                .targetAccountNumber(request.getTargetAccountNumber())
                .amount(request.getAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "INR")
                .type(request.getType())
                .status(TransactionStatus.INITIATED)
                .description(request.getDescription())
                .channel(request.getChannel())
                .scheduledAt(request.getScheduledAt())
                .metadata(request.getMetadata())
                .correlationId(UUID.randomUUID())
                .build();

        tx = transactionRepository.save(tx);
        idempotencyService.store(request.getIdempotencyKey(), tx.getId());

        log.info("Transaction created: id={} ref={} type={} amount={}",
                tx.getId(), tx.getReferenceNumber(), tx.getType(), tx.getAmount());

        // 3. Store outbox event for initiated
        saveOutboxEvent(tx.getId().toString(), TransactionEventPublisher.TOPIC_INITIATED,
                new TransactionInitiatedEvent(
                        tx.getId(), tx.getIdempotencyKey(),
                        tx.getSourceAccountId(), tx.getTargetAccountId(),
                        tx.getSourceAccountNumber(), tx.getTargetAccountNumber(),
                        tx.getAmount(), tx.getCurrency(), tx.getType(),
                        tx.getReferenceNumber(), tx.getCorrelationId(),
                        tx.getChannel() != null ? tx.getChannel().name() : null,
                        tx.getInitiatedAt()
                ));

        // 4. If scheduled, don't process now
        if (request.getScheduledAt() != null && request.getScheduledAt().isAfter(Instant.now())) {
            tx.setStatus(TransactionStatus.PENDING);
            tx = transactionRepository.save(tx);
            return transactionMapper.toResponse(tx);
        }

        // 5. Process transaction (call account service)
        tx = processTransactionWithAccountService(tx);
        return transactionMapper.toResponse(tx);
    }

    /** Calls the account service to perform balance debits/credits and updates the transaction status accordingly. */
    private Transaction processTransactionWithAccountService(Transaction tx) {
        boolean sourceDebited = false;
        BalanceUpdateRequest balanceReq = BalanceUpdateRequest.builder()
                .amount(tx.getAmount())
                .currency(tx.getCurrency())
                .transactionReference(tx.getReferenceNumber())
                .description(tx.getDescription())
                .build();
        try {
            tx.setStatus(TransactionStatus.PROCESSING);
            tx = transactionRepository.save(tx);

            if (tx.getType() == TransactionType.DEPOSIT || tx.getType() == TransactionType.INTEREST_CREDIT) {
                accountServiceClient.creditAccount(tx.getSourceAccountId(),
                        balanceOperationKey(tx, "CREDIT", tx.getSourceAccountId()), balanceReq);
            } else if (tx.getType() == TransactionType.TRANSFER) {
                accountServiceClient.debitAccount(tx.getSourceAccountId(),
                        balanceOperationKey(tx, "DEBIT-SOURCE", tx.getSourceAccountId()), balanceReq);
                sourceDebited = true;
                if (tx.getTargetAccountId() != null) {
                    accountServiceClient.creditAccount(tx.getTargetAccountId(),
                            balanceOperationKey(tx, "CREDIT-TARGET", tx.getTargetAccountId()), balanceReq);
                }
            } else {
                accountServiceClient.debitAccount(tx.getSourceAccountId(),
                        balanceOperationKey(tx, "DEBIT", tx.getSourceAccountId()), balanceReq);
                sourceDebited = true;
            }

            tx.setStatus(TransactionStatus.COMPLETED);
            tx.setCompletedAt(Instant.now());
            tx.setProcessedAt(Instant.now());
            tx = transactionRepository.save(tx);

            saveOutboxEvent(tx.getId().toString(), TransactionEventPublisher.TOPIC_COMPLETED,
                    new TransactionCompletedEvent(
                            tx.getId(), tx.getReferenceNumber(),
                            tx.getSourceAccountId(), tx.getTargetAccountId(),
                            tx.getAmount(), tx.getCurrency(), tx.getType(),
                            tx.getCorrelationId(), tx.getCompletedAt()
                    ));

            log.info("Transaction completed: id={} ref={}", tx.getId(), tx.getReferenceNumber());

        } catch (Exception e) {
            if (tx.getType() == TransactionType.TRANSFER && sourceDebited) {
                try {
                    accountServiceClient.creditAccount(tx.getSourceAccountId(),
                            balanceOperationKey(tx, "COMPENSATE-SOURCE", tx.getSourceAccountId()),
                            balanceReq);
                    log.warn("Compensated source debit for failed transfer: id={}", tx.getId());
                } catch (Exception compensationError) {
                    log.error("CRITICAL: source debit compensation failed for transaction {}", tx.getId(), compensationError);
                    tx.setFailureReason("CRITICAL_COMPENSATION_REQUIRED: " + e.getMessage());
                }
            }
            log.error("Transaction processing failed: id={} error={}", tx.getId(), e.getMessage());
            tx.setStatus(TransactionStatus.FAILED);
            tx.setFailureReason(e.getMessage());
            tx.setProcessedAt(Instant.now());
            tx = transactionRepository.save(tx);

            saveOutboxEvent(tx.getId().toString(), TransactionEventPublisher.TOPIC_FAILED,
                    new TransactionFailedEvent(
                            tx.getId(), tx.getReferenceNumber(),
                            tx.getSourceAccountId(), tx.getAmount(), tx.getType(),
                            e.getMessage(), tx.getCorrelationId(), Instant.now()
                    ));
        }
        return tx;
    }

    /** Retrieves a transaction by UUID, throwing TransactionNotFoundException if not found. */
    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(UUID id) {
        return transactionRepository.findById(id)
                .map(transactionMapper::toResponse)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "Transaction not found with id: " + id));
    }

    /** Retrieves a transaction by its reference number, throwing TransactionNotFoundException if not found. */
    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getTransactionByReference(String referenceNumber) {
        return transactionRepository.findByReferenceNumber(referenceNumber)
                .map(transactionMapper::toResponse)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "Transaction not found with reference: " + referenceNumber));
    }

    /** Returns paginated transactions for an account where it appears as either source or target. */
    @Override
    @Transactional(readOnly = true)
    public Page<TransactionResponse> getAccountTransactions(UUID accountId, Pageable pageable) {
        return transactionRepository
                .findBySourceAccountIdOrTargetAccountIdOrderByCreatedAtDesc(accountId, accountId, pageable)
                .map(transactionMapper::toResponse);
    }

    /** Reverses a COMPLETED transaction by applying compensating balance adjustments and publishing a reversed event. */
    @Override
    @Transactional
    public TransactionResponse reverseTransaction(UUID id, String reason) {
        Transaction tx = transactionRepository.findById(id)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "Transaction not found with id: " + id));

        if (tx.getStatus() != TransactionStatus.COMPLETED) {
            throw new InvalidTransactionStateException(
                    "Only COMPLETED transactions can be reversed. Current status: " + tx.getStatus());
        }

        try {
            BalanceUpdateRequest balanceReq = BalanceUpdateRequest.builder()
                    .amount(tx.getAmount())
                    .currency(tx.getCurrency())
                    .transactionReference("REV-" + tx.getReferenceNumber())
                    .description("Reversal: " + reason)
                    .build();

            if (tx.getType() == TransactionType.DEPOSIT || tx.getType() == TransactionType.INTEREST_CREDIT) {
                accountServiceClient.debitAccount(tx.getSourceAccountId(),
                        balanceOperationKey(tx, "REVERSAL-DEBIT", tx.getSourceAccountId()), balanceReq);
            } else if (tx.getType() == TransactionType.TRANSFER) {
                accountServiceClient.creditAccount(tx.getSourceAccountId(),
                        balanceOperationKey(tx, "REVERSAL-CREDIT-SOURCE", tx.getSourceAccountId()), balanceReq);
                if (tx.getTargetAccountId() != null) {
                    accountServiceClient.debitAccount(tx.getTargetAccountId(),
                            balanceOperationKey(tx, "REVERSAL-DEBIT-TARGET", tx.getTargetAccountId()), balanceReq);
                }
            } else {
                accountServiceClient.creditAccount(tx.getSourceAccountId(),
                        balanceOperationKey(tx, "REVERSAL-CREDIT", tx.getSourceAccountId()), balanceReq);
            }
        } catch (Exception e) {
            log.error("Failed to reverse account balances for transaction {}: {}", id, e.getMessage());
            throw new InvalidTransactionStateException(
                    "Reversal failed due to account service error: " + e.getMessage());
        }

        tx.setStatus(TransactionStatus.REVERSED);
        tx.setFailureReason(reason);
        tx = transactionRepository.save(tx);

        saveOutboxEvent(tx.getId().toString(), TransactionEventPublisher.TOPIC_REVERSED,
                new TransactionReversedEvent(
                        tx.getId(), tx.getReferenceNumber(),
                        tx.getSourceAccountId(), tx.getTargetAccountId(),
                        tx.getAmount(), tx.getType(), reason,
                        tx.getCorrelationId(), Instant.now()
                ));

        log.info("Transaction reversed: id={} reason={}", tx.getId(), reason);
        return transactionMapper.toResponse(tx);
    }

    /** Processes a bulk transfer by creating individual transactions per item and grouping them under a bulk ID. */
    @Override
    @Transactional
    public List<TransactionResponse> processBulkTransfer(BulkTransferRequest request) {
        UUID bulkId = UUID.randomUUID();
        List<TransactionResponse> results = new ArrayList<>();

        for (BulkTransferRequest.BulkTransferItem item : request.getItems()) {
            TransactionRequest txRequest = TransactionRequest.builder()
                    .idempotencyKey(UUID.randomUUID())
                    .sourceAccountId(request.getSourceAccountId())
                    .sourceAccountNumber(request.getSourceAccountNumber())
                    .targetAccountId(item.getTargetAccountId())
                    .targetAccountNumber(item.getTargetAccountNumber())
                    .amount(item.getAmount())
                    .currency("INR")
                    .type(TransactionType.TRANSFER)
                    .description(item.getDescription())
                    .build();

            try {
                TransactionResponse response = initiateTransaction(txRequest);
                // tag with bulk ID after creation
                transactionRepository.findById(response.getId()).ifPresent(tx -> {
                    tx.setBulkTransactionId(bulkId);
                    transactionRepository.save(tx);
                });
                results.add(response);
            } catch (Exception e) {
                log.error("Bulk transfer item failed for target {}: {}",
                        item.getTargetAccountNumber(), e.getMessage());
                results.add(TransactionResponse.builder()
                        .sourceAccountId(request.getSourceAccountId())
                        .targetAccountId(item.getTargetAccountId())
                        .targetAccountNumber(item.getTargetAccountNumber())
                        .amount(item.getAmount())
                        .status(TransactionStatus.FAILED)
                        .failureReason(e.getMessage())
                        .bulkTransactionId(bulkId)
                        .build());
            }
        }

        log.info("Bulk transfer completed: bulkId={} items={} succeeded={}",
                bulkId, request.getItems().size(),
                results.stream().filter(r -> r.getStatus() == TransactionStatus.COMPLETED).count());
        return results;
    }

    /** Scheduled task that runs every 60 seconds to process all pending transactions whose scheduled time has elapsed. */
    @Override
    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void processScheduledTransactions() {
        List<Transaction> scheduled = transactionRepository
                .findByStatusAndScheduledAtBefore(TransactionStatus.PENDING, Instant.now());

        if (scheduled.isEmpty()) return;

        log.info("Processing {} scheduled transactions", scheduled.size());
        for (Transaction tx : scheduled) {
            try {
                processTransactionWithAccountService(tx);
            } catch (Exception e) {
                log.error("Failed to process scheduled transaction {}: {}", tx.getId(), e.getMessage());
            }
        }
    }

    /** Serializes the given event and persists it as an unpublished outbox event for reliable delivery. */
    private void saveOutboxEvent(String aggregateId, String eventType, Object event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .aggregateId(aggregateId)
                    .aggregateType("TRANSACTION")
                    .eventType(eventType)
                    .payload(payload)
                    .build();
            outboxEventRepository.save(outboxEvent);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox event for aggregate {}: {}", aggregateId, e.getMessage());
        }
    }

    private UUID balanceOperationKey(Transaction transaction, String operation, UUID accountId) {
        String source = transaction.getIdempotencyKey() + "|" + operation + "|" + accountId;
        return UUID.nameUUIDFromBytes(source.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
