package com.pulsepay.transaction.event;

import com.pulsepay.transaction.domain.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Kafka event record published when a transaction fails due to processing or fraud detection errors.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record TransactionFailedEvent(
        UUID transactionId,
        String referenceNumber,
        UUID sourceAccountId,
        BigDecimal amount,
        TransactionType type,
        String failureReason,
        UUID correlationId,
        Instant failedAt
) {}
