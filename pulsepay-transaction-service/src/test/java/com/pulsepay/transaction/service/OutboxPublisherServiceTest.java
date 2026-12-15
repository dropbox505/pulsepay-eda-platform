package com.pulsepay.transaction.service;

import com.pulsepay.transaction.domain.entity.OutboxEvent;
import com.pulsepay.transaction.kafka.producer.TransactionEventPublisher;
import com.pulsepay.transaction.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherServiceTest {

    @Mock
    OutboxEventRepository outboxEventRepository;

    @Mock
    TransactionEventPublisher transactionEventPublisher;

    @InjectMocks
    OutboxPublisherService service;

    @Test
    void publishPendingEvents_no_pending_does_nothing() {
        when(outboxEventRepository.findByPublishedFalseAndRetryCountLessThan(anyInt()))
                .thenReturn(Collections.emptyList());

        service.publishPendingEvents();

        verifyNoInteractions(transactionEventPublisher);
        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void publishPendingEvents_publishes_event() {
        OutboxEvent event = OutboxEvent.builder()
                .id(UUID.randomUUID())
                .eventType("TRANSACTION_INITIATED")
                .aggregateId("agg-001")
                .payload("{\"id\":\"agg-001\"}")
                .published(false)
                .retryCount(0)
                .build();

        when(outboxEventRepository.findByPublishedFalseAndRetryCountLessThan(5))
                .thenReturn(List.of(event));

        service.publishPendingEvents();

        verify(transactionEventPublisher).publishRaw("TRANSACTION_INITIATED", "agg-001", "{\"id\":\"agg-001\"}");
        assertThat(event.isPublished()).isTrue();
        assertThat(event.getPublishedAt()).isNotNull();
        verify(outboxEventRepository).save(event);
    }

    @Test
    void publishPendingEvents_publish_fails_increments_retry() {
        OutboxEvent event = OutboxEvent.builder()
                .id(UUID.randomUUID())
                .eventType("TRANSACTION_INITIATED")
                .aggregateId("agg-002")
                .payload("{}")
                .published(false)
                .retryCount(0)
                .build();

        when(outboxEventRepository.findByPublishedFalseAndRetryCountLessThan(5))
                .thenReturn(List.of(event));
        doThrow(new RuntimeException("Kafka unavailable"))
                .when(transactionEventPublisher).publishRaw(any(), any(), any());

        service.publishPendingEvents();

        assertThat(event.isPublished()).isFalse();
        assertThat(event.getRetryCount()).isEqualTo(1);
        assertThat(event.getErrorMessage()).isNotBlank();
        verify(outboxEventRepository).save(event);
    }

    @Test
    void publishPendingEvents_multiple_events() {
        OutboxEvent e1 = OutboxEvent.builder().id(UUID.randomUUID()).eventType("T1").aggregateId("a1").payload("{}").published(false).retryCount(0).build();
        OutboxEvent e2 = OutboxEvent.builder().id(UUID.randomUUID()).eventType("T2").aggregateId("a2").payload("{}").published(false).retryCount(0).build();
        OutboxEvent e3 = OutboxEvent.builder().id(UUID.randomUUID()).eventType("T3").aggregateId("a3").payload("{}").published(false).retryCount(0).build();

        when(outboxEventRepository.findByPublishedFalseAndRetryCountLessThan(5))
                .thenReturn(List.of(e1, e2, e3));

        service.publishPendingEvents();

        verify(transactionEventPublisher, times(3)).publishRaw(anyString(), anyString(), anyString());
        verify(outboxEventRepository, times(3)).save(any());
    }
}
