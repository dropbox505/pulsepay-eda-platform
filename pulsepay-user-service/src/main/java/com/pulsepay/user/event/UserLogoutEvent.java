package com.pulsepay.user.event;

import lombok.Builder;

import java.time.Instant;

/**
 * Kafka event record published to the user-events topic after a user logs out from one or all devices.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Builder
public record UserLogoutEvent(
        String userId,
        String email,
        String logoutMethod,
        Instant logoutAt
) {
    public static final String EVENT_TYPE = "USER_LOGOUT";
    public static final String METHOD_SINGLE     = "SINGLE";
    public static final String METHOD_ALL_DEVICES = "ALL_DEVICES";
}
