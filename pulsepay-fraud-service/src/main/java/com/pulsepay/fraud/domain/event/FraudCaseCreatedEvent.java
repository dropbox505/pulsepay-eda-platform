package com.pulsepay.fraud.domain.event;

import java.time.Instant;
import java.util.List;

/**
 * Immutable domain event published to Kafka when a fraud case is created for a fraudulent account opening.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record FraudCaseCreatedEvent(
        String eventId,
        String eventType,
        String fraudCaseId,
        String accountId,
        String customerId,
        double fraudScore,
        List<String> riskFactors,
        String caseStatus,
        String assignedTo,
        Instant timestamp,
        String correlationId,
        int version
) {
    /** Compact constructor that defaults caseStatus to OPEN and assignedTo to empty string if null. */
    public FraudCaseCreatedEvent {
        if (caseStatus == null) caseStatus = "OPEN";
        if (assignedTo == null) assignedTo = "";
    }
}
