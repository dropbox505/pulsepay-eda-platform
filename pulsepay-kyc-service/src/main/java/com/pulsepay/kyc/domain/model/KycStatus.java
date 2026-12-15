package com.pulsepay.kyc.domain.model;

/**
 * Enumeration of possible KYC verification statuses for a customer account.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public enum KycStatus {
    PENDING,
    IN_PROGRESS,
    APPROVED,
    REJECTED,
    MANUAL_REVIEW
}
