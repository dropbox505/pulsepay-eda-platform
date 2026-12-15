package com.pulsepay.account.domain.event;

import java.time.Instant;

/**
 * Domain event published when a bank account is suspended due to fraud or policy violation.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record AccountSuspendedEvent(
    String eventId,
    String eventType,
    String accountId,
    String customerId,
    String suspensionReason,
    String suspendedBy,
    String expectedResolutionDate,
    Instant timestamp,
    String correlationId,
    int version
) {}
