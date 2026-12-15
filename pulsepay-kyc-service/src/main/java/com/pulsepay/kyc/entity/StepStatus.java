package com.pulsepay.kyc.entity;

/**
 * Enumeration representing the outcome status of an individual KYC verification step.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public enum StepStatus {
    PENDING,
    PASSED,
    FAILED,
    SKIPPED
}
