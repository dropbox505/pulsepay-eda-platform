package com.pulsepay.audit.infrastructure.adapter.in.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Event DTO representing a KYC-completed domain event consumed from the Kafka KYC topic.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class KycCompletedEvent {

    private String eventId;
    private String accountId;
    private String customerId;
    private String customerName;
    /** APPROVED or REJECTED */
    private String kycStatus;
    private String rejectionReason;
    private Double riskScore;
    private String correlationId;
    private LocalDateTime timestamp;
}
