package com.pulsepay.kyc.infrastructure.dto;

import com.pulsepay.kyc.domain.model.KycStatus;
import com.pulsepay.kyc.domain.model.StepStatus;
import com.pulsepay.kyc.domain.model.StepType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Data transfer object representing a full KYC record including verification steps for API responses.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KycRecordDto {
    private UUID id;
    private String kycId;
    private String accountId;
    private String customerId;
    private String customerName;
    private KycStatus kycStatus;
    private Integer riskScore;
    private List<VerificationStepDto> verificationSteps;
    private String documentType;
    private String documentNumber;
    private String rejectionReason;
    private String reviewedBy;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime reviewedAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;

    /**
     * Nested DTO representing a single verification step within a KYC record response.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class VerificationStepDto {
        private UUID id;
        private StepType stepType;
        private StepStatus status;
        private String result;

        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        private LocalDateTime completedAt;
    }
}
