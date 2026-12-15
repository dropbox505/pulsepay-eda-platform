package com.pulsepay.fraud.domain.model;

/**
 * Enumeration of possible fraud evaluation statuses assigned to an account after fraud assessment.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public enum FraudStatus {
    CLEAN,
    SUSPICIOUS,
    FRAUDULENT
}
