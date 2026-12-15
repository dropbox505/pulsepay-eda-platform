package com.pulsepay.fraud.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Domain entity representing a fraud evaluation record for an account opening event.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Entity
@Table(name = "fraud_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "fraud_id", unique = true, nullable = false)
    private String fraudId;

    @Column(name = "account_id", unique = true, nullable = false)
    private String accountId;

    @Column(name = "customer_id")
    private String customerId;

    @Column(name = "fraud_score")
    private Double fraudScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "fraud_status", nullable = false)
    private FraudStatus fraudStatus;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "fraud_risk_factors", joinColumns = @JoinColumn(name = "fraud_record_id"))
    @Column(name = "risk_factor")
    @Builder.Default
    private List<String> riskFactors = new ArrayList<>();

    @Column(name = "ip_address")
    private String ipAddress;

    @Column(name = "device_fingerprint")
    private String deviceFingerprint;

    @Column(name = "geo_location")
    private String geoLocation;

    @Column(name = "evaluation_details", columnDefinition = "TEXT")
    private String evaluationDetails;

    @Column(name = "initial_deposit")
    private Double initialDeposit;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version")
    private Long version;

    @PrePersist
    /** Sets createdAt and updatedAt timestamps before the entity is first persisted. */
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    /** Updates the updatedAt timestamp whenever the entity is modified. */
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
