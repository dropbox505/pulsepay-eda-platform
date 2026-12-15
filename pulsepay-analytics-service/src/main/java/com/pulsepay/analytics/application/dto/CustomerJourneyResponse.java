package com.pulsepay.analytics.application.dto;

import com.pulsepay.analytics.domain.model.JourneyStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO that represents the end-to-end customer onboarding journey, including timestamps for each processing step.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerJourneyResponse {

    private UUID id;
    private String journeyId;
    private String accountId;
    private String customerId;
    private LocalDateTime journeyStarted;
    private LocalDateTime accountCreated;
    private LocalDateTime kycInitiated;
    private LocalDateTime kycCompleted;
    private LocalDateTime fraudChecked;
    private LocalDateTime notificationSent;
    private LocalDateTime journeyCompleted;
    private Long totalDurationMs;
    private JourneyStatus finalStatus;
    private String kycStatus;
    private String fraudStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Computed field: average duration per completed step
    private Long averageStepDurationMs;
}
