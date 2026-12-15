package com.pulsepay.audit.infrastructure.adapter.in.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Event DTO representing a notification-requested domain event consumed from the Kafka notification topic.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class NotificationRequestedEvent {

    private String eventId;
    private String accountId;
    private String customerId;
    /** EMAIL, SMS, or PUSH */
    private String notificationType;
    private String recipient;
    private String subject;
    private String message;
    private String correlationId;
    private LocalDateTime timestamp;
}
