package com.pulsepay.notification.domain.model;

/**
 * Enumeration of possible lifecycle statuses for a notification record.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public enum NotificationStatus {
    PENDING,
    SENT,
    FAILED,
    RETRYING
}
