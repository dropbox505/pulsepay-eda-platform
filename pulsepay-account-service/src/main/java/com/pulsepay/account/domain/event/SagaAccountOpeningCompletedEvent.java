package com.pulsepay.account.domain.event;

import java.time.Instant;

/**
 * Domain event published when the account-opening saga completes successfully after KYC and fraud checks.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record SagaAccountOpeningCompletedEvent(
    String eventId,
    String eventType,
    String sagaId,
    String accountId,
    String customerId,
    String accountNumber,
    String kycStatus,
    String fraudStatus,
    long totalDurationMs,
    Instant completedAt,
    Instant timestamp,
    String correlationId,
    int version
) {}
