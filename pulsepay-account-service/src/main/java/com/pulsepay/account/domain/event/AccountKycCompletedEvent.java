package com.pulsepay.account.domain.event;

import com.pulsepay.account.domain.model.KycStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Domain event carrying the outcome of the KYC verification process for a customer account.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountKycCompletedEvent {

    private String eventId;
    private String accountId;
    private String customerId;
    private KycStatus kycStatus;
    private String rejectionReason;
    private LocalDateTime occurredAt;

    @Builder.Default
    private String eventType = "ACCOUNT_KYC_COMPLETED";
}
