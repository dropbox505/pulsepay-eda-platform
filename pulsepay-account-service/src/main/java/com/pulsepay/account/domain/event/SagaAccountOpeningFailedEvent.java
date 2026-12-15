package com.pulsepay.account.domain.event;

import java.time.Instant;

/**
 * Domain event published when the account-opening saga fails due to KYC rejection or fraud detection.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record SagaAccountOpeningFailedEvent(
    String eventId,
    String eventType,
    String sagaId,
    String accountId,
    String customerId,
    String failureReason,
    String failedAt,
    String compensationStatus,
    Instant timestamp,
    String correlationId,
    int version
) {}
