package com.pulsepay.kyc.domain.model;

/**
 * Enumeration of the distinct verification step types performed during the KYC process.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public enum StepType {
    DOCUMENT_CHECK,
    IDENTITY_VERIFICATION,
    ADDRESS_VERIFICATION,
    SANCTIONS_CHECK,
    PEP_CHECK
}
