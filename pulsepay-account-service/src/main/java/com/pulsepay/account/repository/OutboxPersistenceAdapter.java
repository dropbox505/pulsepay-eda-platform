package com.pulsepay.account.repository;

import com.pulsepay.account.entity.OutboxEvent;
import com.pulsepay.account.entity.OutboxStatus;
import com.pulsepay.account.interfaces.OutboxRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OutboxPersistenceAdapter implements OutboxRepository {

    private final OutboxJpaRepository jpaRepository;

    @Override
    public OutboxEvent save(OutboxEvent outboxEvent) {
        return jpaRepository.save(outboxEvent);
    }

    @Override
    public Optional<OutboxEvent> findById(UUID id) {
        return jpaRepository.findById(id);
    }

    @Override
    public List<OutboxEvent> findByStatus(OutboxStatus status) {
        return jpaRepository.findByStatus(status);
    }

    @Override
    public List<OutboxEvent> findPendingEventsWithRetryLimit(int maxRetries) {
        return jpaRepository.findPendingEventsWithRetryLimit(maxRetries);
    }

    @Override
    public List<OutboxEvent> findPendingEventsForUpdate(int maxRetries) {
        return jpaRepository.findPendingEventsForUpdate(maxRetries);
    }

    @Override
    public void updateStatus(UUID id, OutboxStatus status) {
        jpaRepository.updateStatus(id, status);
    }

    @Override
    public void incrementRetryCount(UUID id) {
        jpaRepository.incrementRetryCount(id);
    }

    @Override
    public void deleteProcessedEvents() {
        jpaRepository.deletePublishedEventsBefore(LocalDateTime.now().minusDays(7));
    }
}
