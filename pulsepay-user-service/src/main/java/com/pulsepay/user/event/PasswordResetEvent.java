package com.pulsepay.user.event;

import lombok.Builder;

import java.time.Instant;

/**
 * Kafka event record published to the user-events topic when a user requests a password reset.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Builder
public record PasswordResetEvent(
        String userId,
        String email,
        String fullName,
        String resetUrl,
        Instant requestedAt
) {
    public static final String EVENT_TYPE = "PASSWORD_RESET_REQUESTED";
}
