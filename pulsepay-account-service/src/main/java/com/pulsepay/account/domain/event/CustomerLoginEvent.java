package com.pulsepay.account.domain.event;

import java.time.Instant;

/**
 * Domain event published when a customer successfully authenticates into the PulsePay platform.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record CustomerLoginEvent(
    String eventId,
    String eventType,
    String customerId,
    String ipAddress,
    String deviceInfo,
    String loginStatus,
    Instant timestamp,
    String correlationId,
    int version
) {}
