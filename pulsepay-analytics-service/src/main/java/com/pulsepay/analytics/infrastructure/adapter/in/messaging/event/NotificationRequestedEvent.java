package com.pulsepay.analytics.infrastructure.adapter.in.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Kafka event payload representing a request to send a notification to a customer as part of the account onboarding flow.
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
    private String notificationType;
    private String recipient;
    private String subject;
    private String message;
    private String correlationId;
    private LocalDateTime timestamp;
}
