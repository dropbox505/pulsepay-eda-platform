package com.pulsepay.account.domain.model;

/**
 * Represents the processing status of an outbox event used in the Outbox Pattern.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public enum OutboxStatus {
    PENDING,
    PUBLISHED,
    FAILED
}
