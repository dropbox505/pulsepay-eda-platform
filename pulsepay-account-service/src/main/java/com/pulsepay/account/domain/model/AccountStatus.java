package com.pulsepay.account.domain.model;

/**
 * Represents the lifecycle status of a bank account within the PulsePay platform.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public enum AccountStatus {
    PENDING_KYC,
    ACTIVE,
    SUSPENDED,
    CLOSED
}
