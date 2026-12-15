package com.pulsepay.analytics.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO that aggregates all-time analytics totals and the last 7 days trend for the analytics dashboard.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummaryResponse {

    private Long totalAccountsOpened;
    private Long totalAccountsApproved;
    private Long totalAccountsRejected;
    private Long totalKycApproved;
    private Long totalKycRejected;
    private Long totalFraudDetected;
    private BigDecimal averageDepositAmount;
    private List<AccountAnalyticsResponse> last7DaysTrend;
    private double kycApprovalRate;
    private double fraudRate;
    private LocalDateTime generatedAt;
}
