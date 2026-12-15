package com.pulsepay.analytics.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO that carries daily account analytics data including account counts, deposit amounts, KYC and fraud metrics.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountAnalyticsResponse {

    private UUID id;
    private String analyticsId;
    private LocalDate date;
    private Long totalAccountsOpened;
    private Long totalAccountsApproved;
    private Long totalAccountsRejected;
    private BigDecimal totalDepositAmount;
    private BigDecimal averageDepositAmount;
    private Long totalKycApproved;
    private Long totalKycRejected;
    private Long totalFraudDetected;
    private Double averageKycRiskScore;
    private Double averageFraudScore;
    private String accountsByType;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Computed field
    private double conversionRate;
}
