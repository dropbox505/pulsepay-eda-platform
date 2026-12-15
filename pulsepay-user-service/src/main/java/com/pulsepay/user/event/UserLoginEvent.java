package com.pulsepay.user.event;

import lombok.Builder;

import java.time.Instant;

/**
 * Kafka event record published to the user-events topic after a successful user login.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Builder
public record UserLoginEvent(
        String userId,
        String email,
        String loginMethod,
        String ipAddress,
        Instant loginAt
) {
    public static final String EVENT_TYPE = "USER_LOGIN";
}
