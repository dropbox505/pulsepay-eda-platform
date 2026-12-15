package com.pulsepay.fraud.events;

import java.time.Instant;

/**
 * Immutable domain event published to Kafka when a fraud alert is raised for a suspicious or fraudulent account.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record FraudAlertRaisedEvent(
        String eventId,
        String eventType,
        String fraudAlertId,
        String accountId,
        String customerId,
        String alertType,
        String severity,
        String description,
        Instant timestamp,
        String correlationId,
        int version
) {}
