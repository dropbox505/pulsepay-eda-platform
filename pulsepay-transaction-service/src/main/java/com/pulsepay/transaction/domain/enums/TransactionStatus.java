package com.pulsepay.transaction.domain.enums;

/**
 * Enumeration of lifecycle states a transaction can pass through from initiation to completion.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public enum TransactionStatus {
    INITIATED,
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED,
    REVERSED
}
