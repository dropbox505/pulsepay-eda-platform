package com.pulsepay.user.event;

import java.time.Instant;

public interface UserDomainEvent {
    String eventId();

    String eventType();

    int eventVersion();

    String correlationId();

    Instant occurredAt();
}
