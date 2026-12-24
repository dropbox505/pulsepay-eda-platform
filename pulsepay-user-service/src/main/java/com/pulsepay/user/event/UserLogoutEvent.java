package com.pulsepay.user.event;

import lombok.Builder;

import java.time.Instant;

/**
 * User event published after a user logs out from one or all devices.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Builder
public record UserLogoutEvent(
        String eventId,
        String eventType,
        int eventVersion,
        String correlationId,
        String userId,
        String email,
        String logoutMethod,
        Instant occurredAt
) implements UserDomainEvent {
    public static final String EVENT_TYPE = "USER_LOGOUT";
    public static final String METHOD_SINGLE     = "SINGLE";
    public static final String METHOD_ALL_DEVICES = "ALL_DEVICES";
}
