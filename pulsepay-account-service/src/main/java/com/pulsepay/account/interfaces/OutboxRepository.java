package com.pulsepay.account.interfaces;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.pulsepay.account.entity.OutboxEvent;
import com.pulsepay.account.entity.OutboxStatus;

public interface OutboxRepository {

    OutboxEvent save(OutboxEvent outboxEvent);

    Optional<OutboxEvent> findById(UUID id);

    List<OutboxEvent> findByStatus(OutboxStatus status);

    List<OutboxEvent> findPendingEventsWithRetryLimit(int maxRetries);

    List<OutboxEvent> findPendingEventsForUpdate(int maxRetries);

    void updateStatus(UUID id, OutboxStatus status);

    void incrementRetryCount(UUID id);

    void deleteProcessedEvents();
}
