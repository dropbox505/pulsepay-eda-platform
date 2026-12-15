package com.pulsepay.analytics.domain.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * JPA entity representing daily aggregated account analytics, including account counts, deposit amounts, KYC and fraud metrics.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "account_analytics")
public class AccountAnalytics {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "analytics_id", unique = true, nullable = false)
    private String analyticsId;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Builder.Default
    @Column(name = "total_accounts_opened")
    private Long totalAccountsOpened = 0L;

    @Builder.Default
    @Column(name = "total_accounts_approved")
    private Long totalAccountsApproved = 0L;

    @Builder.Default
    @Column(name = "total_accounts_rejected")
    private Long totalAccountsRejected = 0L;

    @Builder.Default
    @Column(name = "total_deposit_amount", precision = 19, scale = 4)
    private BigDecimal totalDepositAmount = BigDecimal.ZERO;

    @Column(name = "average_deposit_amount", precision = 19, scale = 4)
    private BigDecimal averageDepositAmount;

    @Builder.Default
    @Column(name = "total_kyc_approved")
    private Long totalKycApproved = 0L;

    @Builder.Default
    @Column(name = "total_kyc_rejected")
    private Long totalKycRejected = 0L;

    @Builder.Default
    @Column(name = "total_fraud_detected")
    private Long totalFraudDetected = 0L;

    @Column(name = "average_kyc_risk_score")
    private Double averageKycRiskScore;

    @Column(name = "average_fraud_score")
    private Double averageFraudScore;

    @Column(name = "accounts_by_type", columnDefinition = "TEXT")
    private String accountsByType;

    // -------------------------------------------------------------------------
    //  Extended fields — added in V3 migration
    // -------------------------------------------------------------------------

    @Builder.Default
    @Column(name = "total_customers_registered")
    private Long totalCustomersRegistered = 0L;

    @Builder.Default
    @Column(name = "total_logins")
    private Long totalLogins = 0L;

    @Builder.Default
    @Column(name = "total_logins_failed")
    private Long totalLoginsFailed = 0L;

    @Builder.Default
    @Column(name = "total_kyc_initiated")
    private Long totalKycInitiated = 0L;

    @Builder.Default
    @Column(name = "total_manual_reviews")
    private Long totalManualReviews = 0L;

    @Builder.Default
    @Column(name = "total_fraud_alerts_raised")
    private Long totalFraudAlertsRaised = 0L;

    @Builder.Default
    @Column(name = "total_fraud_cases_created")
    private Long totalFraudCasesCreated = 0L;

    @Builder.Default
    @Column(name = "total_notifications_sent")
    private Long totalNotificationsSent = 0L;

    @Builder.Default
    @Column(name = "total_notifications_delivered")
    private Long totalNotificationsDelivered = 0L;

    @Builder.Default
    @Column(name = "total_notifications_failed")
    private Long totalNotificationsFailed = 0L;

    @Builder.Default
    @Column(name = "total_suspicious_activities")
    private Long totalSuspiciousActivities = 0L;

    @Builder.Default
    @Column(name = "average_account_opening_time_ms")
    private Double averageAccountOpeningTimeMs = 0.0;

    @Builder.Default
    @Column(name = "notification_delivery_rate")
    private Double notificationDeliveryRate = 0.0;

    @Builder.Default
    @Column(name = "login_success_rate")
    private Double loginSuccessRate = 0.0;

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
