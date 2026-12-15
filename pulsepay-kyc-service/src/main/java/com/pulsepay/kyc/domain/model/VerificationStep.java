package com.pulsepay.kyc.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * JPA entity representing an individual verification step performed as part of a KYC record.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Entity
@Table(name = "verification_steps")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationStep {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "kyc_record_id", nullable = false)
    private KycRecord kycRecord;

    @Enumerated(EnumType.STRING)
    @Column(name = "step_type", nullable = false)
    private StepType stepType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private StepStatus status;

    @Column(name = "result", length = 1000)
    private String result;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
