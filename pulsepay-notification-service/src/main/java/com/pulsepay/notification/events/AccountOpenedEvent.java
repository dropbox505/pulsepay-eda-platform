package com.pulsepay.notification.events;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Inbound Kafka event DTO representing the opening of a new account in the PulsePay platform.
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
    private String customerEmail;
    private String customerPhone;
    private String accountType;
    private BigDecimal initialDeposit;
    private String currency;
    private String correlationId;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;
}
