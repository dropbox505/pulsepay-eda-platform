package com.pulsepay.user.event;

import lombok.Builder;

import java.time.Instant;

/**
 * Kafka event record published to the user-events topic after a new user completes registration.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Builder
public record UserRegisteredEvent(
        String userId,
        String email,
        String phoneNumber,
        String fullName,
        Instant registeredAt
) {
    public static final String EVENT_TYPE = "USER_REGISTERED";
}
