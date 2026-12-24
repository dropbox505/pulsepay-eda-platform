package com.pulsepay.user.event;

import lombok.Builder;

import java.time.Instant;

/**
 * User event published when a user requests a password reset.
 */
@Builder
public record UserPasswordResetRequestedEvent(
        String eventId,
        String eventType,
        int eventVersion,
        String correlationId,
        String userId,
        String email,
        String fullName,
        Instant occurredAt
) implements UserDomainEvent {
    public static final String EVENT_TYPE = "USER_PASSWORD_RESET_REQUESTED";
}
