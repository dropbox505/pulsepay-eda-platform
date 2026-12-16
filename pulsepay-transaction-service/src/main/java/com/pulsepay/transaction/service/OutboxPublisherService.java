package com.pulsepay.transaction.service;

import com.pulsepay.transaction.entity.OutboxEvent;
import com.pulsepay.transaction.kafka.producer.TransactionEventPublisher;
import com.pulsepay.transaction.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Scheduled service that polls the outbox table and publishes unpublished events to Kafka for reliable delivery.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisherService {

    private static final int MAX_RETRIES = 5;

    private final OutboxEventRepository outboxEventRepository;
    private final TransactionEventPublisher transactionEventPublisher;

    /** Runs every 5 seconds to publish all pending outbox events to Kafka, with retry tracking and error recording. */
    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxEventRepository.findPendingEventsForUpdate(MAX_RETRIES);

        if (pending.isEmpty()) return;

        log.debug("Publishing {} pending outbox events", pending.size());

        for (OutboxEvent event : pending) {
            try {
                transactionEventPublisher.publishRaw(
                        event.getEventType(),
                        event.getAggregateId(),
                        event.getPayload()
                );
                event.setPublished(true);
                event.setPublishedAt(Instant.now());
                log.debug("Published outbox event id={} type={}", event.getId(), event.getEventType());
            } catch (Exception e) {
                event.setRetryCount(event.getRetryCount() + 1);
                event.setErrorMessage(e.getMessage());
                log.warn("Failed to publish outbox event id={} type={} attempt={}: {}",
                        event.getId(), event.getEventType(), event.getRetryCount(), e.getMessage());
            }
            outboxEventRepository.save(event);
        }
    }

    /** Removes published outbox records after a short replay window. */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void cleanPublishedEvents() {
        outboxEventRepository.deletePublishedEventsBefore(java.time.Instant.now().minus(java.time.Duration.ofDays(7)));
    }
}
