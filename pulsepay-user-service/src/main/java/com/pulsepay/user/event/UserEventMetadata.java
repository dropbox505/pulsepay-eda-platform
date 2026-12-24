package com.pulsepay.user.event;

import org.slf4j.MDC;

import java.time.Instant;
import java.util.UUID;

public record UserEventMetadata(
        String eventId,
        String eventType,
        int eventVersion,
        String correlationId,
        Instant occurredAt
) {
    public static final int CURRENT_VERSION = 1;

    public static UserEventMetadata create(String eventType) {
        String eventId = UUID.randomUUID().toString();
        String correlationId = MDC.get("correlationId");
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = eventId;
        }
        return new UserEventMetadata(eventId, eventType, CURRENT_VERSION, correlationId, Instant.now());
    }
}
