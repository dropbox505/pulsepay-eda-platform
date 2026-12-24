package com.pulsepay.user.event;

import lombok.Builder;

import java.time.Instant;

/**
 * User event published after a new user completes registration.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Builder
public record UserRegisteredEvent(
        String eventId,
        String eventType,
        int eventVersion,
        String correlationId,
        String userId,
        String email,
        String phoneNumber,
        String fullName,
        Instant occurredAt
) implements UserDomainEvent {
    public static final String EVENT_TYPE = "USER_REGISTERED";
}
