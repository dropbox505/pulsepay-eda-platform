package com.pulsepay.kyc.domain.event;

import java.time.Instant;

/**
 * Immutable domain event published when a KYC case is escalated for manual review by an officer.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record KycManualReviewRequestedEvent(
        String eventId,
        String eventType,
        String kycId,
        String accountId,
        String customerId,
        String requestReason,
        String assignedTo,
        String priority,
        Instant timestamp,
        String correlationId,
        int version
) {
    /** Applies default values for assignedTo and priority when not provided. */
    public KycManualReviewRequestedEvent {
        if (assignedTo == null) assignedTo = "";
        if (priority == null) priority = "MEDIUM";
    }
}
