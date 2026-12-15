package com.pulsepay.transaction.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.pulsepay.transaction.enums.TransactionType;

/**
 * Kafka event record published when a completed transaction is reversed and balances are reinstated.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record TransactionReversedEvent(
        UUID transactionId,
        String referenceNumber,
        UUID sourceAccountId,
        UUID targetAccountId,
        BigDecimal amount,
        TransactionType type,
        String reversalReason,
        UUID correlationId,
        Instant reversedAt
) {}
