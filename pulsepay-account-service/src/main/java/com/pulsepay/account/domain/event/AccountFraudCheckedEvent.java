package com.pulsepay.account.domain.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Domain event carrying the result of a fraud check performed on a newly opened account.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountFraudCheckedEvent {

    private String eventId;
    private String accountId;
    private String customerId;
    private double fraudScore;
    private boolean fraudulent;
    private String fraudReason;
    private LocalDateTime occurredAt;

    @Builder.Default
    private String eventType = "ACCOUNT_FRAUD_CHECKED";
}
