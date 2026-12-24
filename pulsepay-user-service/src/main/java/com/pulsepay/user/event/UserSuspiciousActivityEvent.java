package com.pulsepay.user.event;

import lombok.Builder;

import java.time.Instant;

@Builder
public record UserSuspiciousActivityEvent(
        String eventId,
        String eventType,
        int eventVersion,
        String correlationId,
        String userId,
        String email,
        String reason,
        String loginMethod,
        Instant occurredAt
) implements UserDomainEvent {
    public static final String EVENT_TYPE = "USER_SUSPICIOUS_ACTIVITY";
}
