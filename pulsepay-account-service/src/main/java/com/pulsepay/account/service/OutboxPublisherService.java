package com.pulsepay.account.service;

import com.pulsepay.account.constants.KafkaEventConstants;
import com.pulsepay.account.constants.AccountConstants;
import com.pulsepay.account.entity.OutboxEvent;
import com.pulsepay.account.entity.OutboxStatus;
import com.pulsepay.account.events.AccountOpenedEvent;
import com.pulsepay.account.interfaces.EventPublisher;
import com.pulsepay.account.interfaces.OutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Scheduled service that polls the outbox table and publishes pending events to Kafka with retry support.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisherService {


    private final OutboxRepository outboxRepository;
    private final EventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    /** Polls pending outbox events every 5 seconds and publishes them to their respective Kafka topics. */
    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pendingEvents =
                outboxRepository.findPendingEventsForUpdate(AccountConstants.OUTBOX_MAX_RETRY_COUNT);

        if (pendingEvents.isEmpty()) {
            return;
        }

        log.info("Processing {} pending outbox events", pendingEvents.size());

        for (OutboxEvent outboxEvent : pendingEvents) {
            processOutboxEvent(outboxEvent);
        }
    }

    /** Removes published outbox records after a short replay window. */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void cleanPublishedEvents() {
        outboxRepository.deleteProcessedEvents();
    }

    /** Attempts to publish a single outbox event and updates its status or increments its retry counter. */
    private void processOutboxEvent(OutboxEvent outboxEvent) {
        try {
            log.debug("Publishing outbox event: {} for aggregate: {}",
                outboxEvent.getEventType(), outboxEvent.getAggregateId());

            publishEvent(outboxEvent);

            outboxRepository.updateStatus(outboxEvent.getId(), OutboxStatus.PUBLISHED);

            // Set publishedAt by re-saving (or via a custom update)
            log.info("Successfully published outbox event: {} for aggregate: {}",
                outboxEvent.getEventType(), outboxEvent.getAggregateId());

        } catch (Exception e) {
            log.error("Failed to publish outbox event: {} for aggregate: {}. Retry count: {}",
                outboxEvent.getEventType(), outboxEvent.getAggregateId(), outboxEvent.getRetryCount(), e);

            outboxRepository.incrementRetryCount(outboxEvent.getId());

            if (outboxEvent.getRetryCount() + 1 >= AccountConstants.OUTBOX_MAX_RETRY_COUNT) {
                log.error("Max retries exceeded for outbox event: {}. Marking as FAILED.",
                    outboxEvent.getId());
                outboxRepository.updateStatus(outboxEvent.getId(), OutboxStatus.FAILED);
            }
        }
    }

    /** Deserializes and routes the outbox event payload to the appropriate EventPublisher method. */
    private void publishEvent(OutboxEvent outboxEvent) throws Exception {
        String eventType = outboxEvent.getEventType();
        String payload = outboxEvent.getPayload();

        switch (eventType) {
            case KafkaEventConstants.ACCOUNT_OPENED -> {
                AccountOpenedEvent event = objectMapper.readValue(payload, AccountOpenedEvent.class);
                eventPublisher.publishAccountOpenedEvent(event);
            }
            default -> {
                // For other events, publish as generic JSON to topic based on event type
                String topic = deriveTopicFromEventType(eventType);
                eventPublisher.publish(topic, outboxEvent.getAggregateId(), payload);
            }
        }
    }

    /** Derives a Kafka topic name from the event type string using a consistent naming convention. */
    private String deriveTopicFromEventType(String eventType) {
        // Convert ACCOUNT_OPENED -> pulsepay.account.opened
        return KafkaEventConstants.PULSEPAY_ACCOUNT_TOPIC_PREFIX
                + eventType.toLowerCase().replace("account_", "").replace("_", ".");
    }
}
