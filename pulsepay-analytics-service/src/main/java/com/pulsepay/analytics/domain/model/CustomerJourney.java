package com.pulsepay.analytics.domain.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * JPA entity that tracks the full end-to-end onboarding journey of a customer, from account creation through KYC, fraud check, and notification.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "customer_journeys")
public class CustomerJourney {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "journey_id", unique = true, nullable = false)
    private String journeyId;

    @Column(name = "account_id", nullable = false, unique = true)
    private String accountId;

    @Column(name = "customer_id")
    private String customerId;

    @Column(name = "journey_started")
    private LocalDateTime journeyStarted;

    @Column(name = "account_created")
    private LocalDateTime accountCreated;

    @Column(name = "kyc_initiated")
    private LocalDateTime kycInitiated;

    @Column(name = "kyc_completed")
    private LocalDateTime kycCompleted;

    @Column(name = "fraud_checked")
    private LocalDateTime fraudChecked;

    @Column(name = "notification_sent")
    private LocalDateTime notificationSent;

    @Column(name = "journey_completed")
    private LocalDateTime journeyCompleted;

    @Column(name = "total_duration_ms")
    private Long totalDurationMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "final_status")
    private JourneyStatus finalStatus;

    @Column(name = "kyc_status")
    private String kycStatus;

    @Column(name = "fraud_status")
    private String fraudStatus;

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
