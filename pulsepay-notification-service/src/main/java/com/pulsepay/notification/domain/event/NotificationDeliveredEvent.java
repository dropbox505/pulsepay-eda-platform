package com.pulsepay.notification.domain.event;

import java.time.Instant;

/**
 * Domain event published when a notification has been successfully delivered to its recipient.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record NotificationDeliveredEvent(
        String eventId,
        String eventType,
        String notificationId,
        String accountId,
        String customerId,
        String notificationType,
        Instant deliveredAt,
        String provider,
        Instant timestamp,
        String correlationId,
        int version
) {
    /** Compact constructor that defaults provider to an empty string when null. */
    public NotificationDeliveredEvent {
        if (provider == null) provider = "";
    }
}
