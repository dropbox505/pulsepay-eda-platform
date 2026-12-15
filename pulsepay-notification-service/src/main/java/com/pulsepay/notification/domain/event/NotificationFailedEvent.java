package com.pulsepay.notification.domain.event;

import java.time.Instant;

/**
 * Domain event published when a notification delivery attempt has failed, carrying failure reason and retry count.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record NotificationFailedEvent(
        String eventId,
        String eventType,
        String notificationId,
        String accountId,
        String customerId,
        String notificationType,
        String failureReason,
        int retryCount,
        Instant timestamp,
        String correlationId,
        int version
) {}
