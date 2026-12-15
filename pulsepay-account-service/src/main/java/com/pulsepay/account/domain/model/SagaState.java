package com.pulsepay.account.domain.model;

/**
 * Enumerates all possible states in the account-opening saga orchestration workflow.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public enum SagaState {
    STARTED,
    KYC_PENDING,
    KYC_COMPLETED,
    FRAUD_PENDING,
    FRAUD_CHECKED,
    NOTIFICATION_SENT,
    COMPLETED,
    FAILED,
    COMPENSATING,
    COMPENSATED
}
