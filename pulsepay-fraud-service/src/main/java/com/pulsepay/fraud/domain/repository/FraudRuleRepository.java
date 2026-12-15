package com.pulsepay.fraud.domain.repository;

import com.pulsepay.fraud.domain.model.FraudRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repository interface for database access operations on {@link FraudRule} entities.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface FraudRuleRepository extends JpaRepository<FraudRule, UUID> {
    /** Returns all fraud rules that are currently active and eligible for evaluation. */
    List<FraudRule> findByIsActiveTrue();
}
