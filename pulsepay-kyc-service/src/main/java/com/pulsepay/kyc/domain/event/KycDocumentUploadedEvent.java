package com.pulsepay.kyc.domain.event;

import java.time.Instant;

/**
 * Immutable domain event published when a customer uploads a document for KYC verification.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record KycDocumentUploadedEvent(
        String eventId,
        String eventType,
        String kycId,
        String accountId,
        String customerId,
        String documentType,
        String documentUrl,
        Instant uploadedAt,
        Instant timestamp,
        String correlationId,
        int version
) {}
