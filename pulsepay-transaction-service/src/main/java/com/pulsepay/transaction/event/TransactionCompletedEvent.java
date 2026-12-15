package com.pulsepay.transaction.event;

import com.pulsepay.transaction.domain.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Kafka event record published when a transaction has been successfully completed and settled.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record TransactionCompletedEvent(
        UUID transactionId,
        String referenceNumber,
        UUID sourceAccountId,
        UUID targetAccountId,
        BigDecimal amount,
        String currency,
        TransactionType type,
        UUID correlationId,
        Instant completedAt
) {}
