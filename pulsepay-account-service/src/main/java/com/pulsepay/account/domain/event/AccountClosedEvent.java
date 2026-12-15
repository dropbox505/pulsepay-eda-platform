package com.pulsepay.account.domain.event;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Domain event published when a bank account is permanently closed within PulsePay.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record AccountClosedEvent(
    String eventId,
    String eventType,
    String accountId,
    String customerId,
    String closureReason,
    String closedBy,
    BigDecimal finalBalance,
    Instant timestamp,
    String correlationId,
    int version
) {}
