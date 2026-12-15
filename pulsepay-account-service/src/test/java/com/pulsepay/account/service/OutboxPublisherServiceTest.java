package com.pulsepay.account.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.account.entity.OutboxEvent;
import com.pulsepay.account.entity.OutboxStatus;
import com.pulsepay.account.events.AccountOpenedEvent;
import com.pulsepay.account.interfaces.EventPublisher;
import com.pulsepay.account.interfaces.OutboxRepository;
import com.pulsepay.account.service.OutboxPublisherService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OutboxPublisherService Unit Tests")
class OutboxPublisherServiceTest {

    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private OutboxPublisherService outboxPublisherService;

    @Test
    @DisplayName("publishPendingEvents does nothing when no events are pending")
    void publishPendingEvents_no_events_does_nothing() {
        when(outboxRepository.findPendingEventsWithRetryLimit(3)).thenReturn(Collections.emptyList());

        outboxPublisherService.publishPendingEvents();

        verifyNoInteractions(eventPublisher);
        verify(outboxRepository, never()).updateStatus(any(), any());
    }

    @Test
    @DisplayName("publishPendingEvents publishes ACCOUNT_OPENED event and marks PUBLISHED")
    void publishPendingEvents_account_opened_event_published() throws Exception {
        UUID eventId = UUID.randomUUID();
        OutboxEvent outboxEvent = OutboxEvent.builder()
                .id(eventId)
                .aggregateId("ACC-001")
                .aggregateType("Account")
                .eventType("ACCOUNT_OPENED")
                .payload("{\"accountId\":\"ACC-001\"}")
                .retryCount(0)
                .build();

        AccountOpenedEvent accountOpenedEvent = AccountOpenedEvent.builder()
                .accountId("ACC-001")
                .build();

        when(outboxRepository.findPendingEventsWithRetryLimit(3)).thenReturn(List.of(outboxEvent));
        when(objectMapper.readValue(anyString(), eq(AccountOpenedEvent.class))).thenReturn(accountOpenedEvent);

        outboxPublisherService.publishPendingEvents();

        verify(eventPublisher).publishAccountOpenedEvent(accountOpenedEvent);
        verify(outboxRepository).updateStatus(eventId, OutboxStatus.PUBLISHED);
    }

    @Test
    @DisplayName("publishPendingEvents publishes generic event using derived topic")
    void publishPendingEvents_generic_event_published() {
        UUID eventId = UUID.randomUUID();
        OutboxEvent outboxEvent = OutboxEvent.builder()
                .id(eventId)
                .aggregateId("ACC-002")
                .aggregateType("Account")
                .eventType("ACCOUNT_STATUS_CHANGED")
                .payload("{}")
                .retryCount(0)
                .build();

        when(outboxRepository.findPendingEventsWithRetryLimit(3)).thenReturn(List.of(outboxEvent));

        outboxPublisherService.publishPendingEvents();

        verify(eventPublisher).publish(anyString(), eq("ACC-002"), eq("{}"));
        verify(outboxRepository).updateStatus(eventId, OutboxStatus.PUBLISHED);
    }

    @Test
    @DisplayName("publishPendingEvents increments retry count when publish fails")
    void publishPendingEvents_publish_fails_increments_retry() throws Exception {
        UUID eventId = UUID.randomUUID();
        OutboxEvent outboxEvent = OutboxEvent.builder()
                .id(eventId)
                .aggregateId("ACC-003")
                .aggregateType("Account")
                .eventType("ACCOUNT_OPENED")
                .payload("{}")
                .retryCount(0)
                .build();

        when(outboxRepository.findPendingEventsWithRetryLimit(3)).thenReturn(List.of(outboxEvent));
        when(objectMapper.readValue(anyString(), eq(AccountOpenedEvent.class)))
                .thenThrow(new JsonProcessingException("Parse error") {});

        outboxPublisherService.publishPendingEvents();

        verify(outboxRepository).incrementRetryCount(eventId);
    }

    @Test
    @DisplayName("publishPendingEvents marks event FAILED when max retries exceeded")
    void publishPendingEvents_max_retries_marks_failed() throws Exception {
        UUID eventId = UUID.randomUUID();
        // retryCount=2, so retryCount+1 >= MAX_RETRY_COUNT(3) will be true
        OutboxEvent outboxEvent = OutboxEvent.builder()
                .id(eventId)
                .aggregateId("ACC-004")
                .aggregateType("Account")
                .eventType("ACCOUNT_OPENED")
                .payload("{}")
                .retryCount(2)
                .build();

        when(outboxRepository.findPendingEventsWithRetryLimit(3)).thenReturn(List.of(outboxEvent));
        when(objectMapper.readValue(anyString(), eq(AccountOpenedEvent.class)))
                .thenThrow(new JsonProcessingException("Parse error") {});

        outboxPublisherService.publishPendingEvents();

        verify(outboxRepository).incrementRetryCount(eventId);
        verify(outboxRepository).updateStatus(eventId, OutboxStatus.FAILED);
    }
}
