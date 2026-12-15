package com.pulsepay.transaction.event;

import com.pulsepay.transaction.domain.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Kafka event record published when a new transaction is successfully initiated in the system.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record TransactionInitiatedEvent(
        UUID transactionId,
        UUID idempotencyKey,
        UUID sourceAccountId,
        UUID targetAccountId,
        String sourceAccountNumber,
        String targetAccountNumber,
        BigDecimal amount,
        String currency,
        TransactionType type,
        String referenceNumber,
        UUID correlationId,
        String channel,
        Instant initiatedAt
) {}
