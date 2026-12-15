package com.pulsepay.audit.infrastructure.adapter.in.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Event DTO representing an account-opened domain event consumed from the Kafka account topic.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccountOpenedEvent {

    private String eventId;
    private String accountId;
    private String customerId;
    private String customerName;
    private String accountNumber;
    private String accountType;
    private BigDecimal initialDeposit;
    private String currency;
    private String correlationId;
    private LocalDateTime timestamp;
}
