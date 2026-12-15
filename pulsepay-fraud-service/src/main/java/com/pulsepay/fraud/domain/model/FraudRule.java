package com.pulsepay.fraud.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Domain entity representing a configurable fraud detection rule with a name, weight, and active status.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Entity
@Table(name = "fraud_rules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRule {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "rule_name", nullable = false, unique = true)
    private String ruleName;

    @Column(name = "rule_description", length = 500)
    private String ruleDescription;

    @Column(name = "rule_weight", nullable = false)
    private Double ruleWeight;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    /** Sets the createdAt timestamp before the fraud rule is first persisted. */
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
