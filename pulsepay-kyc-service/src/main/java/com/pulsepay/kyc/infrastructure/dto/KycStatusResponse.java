package com.pulsepay.kyc.infrastructure.dto;

import com.pulsepay.kyc.domain.model.KycStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Data transfer object carrying the KYC status summary for the GET-status REST response.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KycStatusResponse {
    private String kycId;
    private String accountId;
    private String customerId;
    private KycStatus kycStatus;
    private Integer riskScore;
    private String rejectionReason;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
}
