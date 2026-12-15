package com.pulsepay.audit.infrastructure.adapter.in.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Event DTO representing a fraud-check-completed domain event consumed from the Kafka fraud topic.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class FraudCheckedEvent {

    private String eventId;
    private String accountId;
    private String customerId;
    /** CLEAR or FRAUDULENT */
    private String fraudStatus;
    private Double fraudScore;
    private String reason;
    private String correlationId;
    private LocalDateTime timestamp;
}
