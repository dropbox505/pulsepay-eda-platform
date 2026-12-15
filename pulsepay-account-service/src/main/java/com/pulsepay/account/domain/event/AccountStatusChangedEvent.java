package com.pulsepay.account.domain.event;

import java.time.Instant;

/**
 * Domain event published whenever a bank account transitions to a different lifecycle status.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record AccountStatusChangedEvent(
    String eventId,
    String eventType,
    String accountId,
    String customerId,
    String previousStatus,
    String newStatus,
    String reason,
    String changedBy,
    Instant timestamp,
    String correlationId,
    int version
) {}
