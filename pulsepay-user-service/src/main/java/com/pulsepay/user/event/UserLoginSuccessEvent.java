package com.pulsepay.user.event;

import lombok.Builder;

import java.time.Instant;

@Builder
public record UserLoginSuccessEvent(
        String eventId,
        String eventType,
        int eventVersion,
        String correlationId,
        String userId,
        String email,
        String loginMethod,
        String ipAddress,
        Instant occurredAt
) implements UserDomainEvent {
    public static final String EVENT_TYPE = "USER_LOGIN_SUCCESS";
}
