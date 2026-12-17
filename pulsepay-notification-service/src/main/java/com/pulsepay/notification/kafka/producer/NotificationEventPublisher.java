package com.pulsepay.notification.kafka.producer;

import com.pulsepay.events.config.KafkaTopics;
import com.pulsepay.notification.events.NotificationDeliveredEvent;
import com.pulsepay.notification.events.NotificationFailedEvent;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, Object>> publishDelivered(NotificationDeliveredEvent event) {
        return kafkaTemplate.send(KafkaTopics.NOTIFICATION_DELIVERED, event.notificationId(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish NotificationDeliveredEvent for notificationId: {}",
                                event.notificationId(), ex);
                    } else {
                        log.debug("Published NotificationDeliveredEvent for notificationId: {}",
                                event.notificationId());
                    }
                });
    }

    @CircuitBreaker(name = "downstream")
    public CompletableFuture<SendResult<String, Object>> publishFailed(NotificationFailedEvent event) {
        return kafkaTemplate.send(KafkaTopics.NOTIFICATION_FAILED, event.notificationId(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish NotificationFailedEvent for notificationId: {}",
                                event.notificationId(), ex);
                    }
                });
    }
}
