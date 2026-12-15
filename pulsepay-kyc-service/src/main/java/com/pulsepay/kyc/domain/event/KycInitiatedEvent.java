package com.pulsepay.kyc.domain.event;

import java.time.Instant;

/**
 * Immutable domain event published when a new KYC verification process is initiated for an account.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record KycInitiatedEvent(
        String eventId,
        String eventType,
        String kycId,
        String accountId,
        String customerId,
        String initiatedBy,
        Instant timestamp,
        String correlationId,
        int version
) {}
