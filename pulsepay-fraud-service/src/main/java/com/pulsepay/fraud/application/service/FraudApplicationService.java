package com.pulsepay.fraud.application.service;

import com.pulsepay.fraud.domain.event.FraudAlertRaisedEvent;
import com.pulsepay.fraud.domain.event.FraudCaseCreatedEvent;
import com.pulsepay.fraud.domain.model.FraudRecord;
import com.pulsepay.fraud.domain.model.FraudRule;
import com.pulsepay.fraud.domain.model.FraudStatus;
import com.pulsepay.fraud.domain.repository.FraudRecordRepository;
import com.pulsepay.fraud.domain.repository.FraudRuleRepository;
import com.pulsepay.fraud.infrastructure.adapter.out.messaging.FraudEventPublisher;
import com.pulsepay.fraud.infrastructure.dto.FraudRuleRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * Application service orchestrating fraud evaluation logic, rule application, event publishing, and record management.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FraudApplicationService {

    private final FraudRecordRepository fraudRecordRepository;
    private final FraudRuleRepository fraudRuleRepository;
    private final FraudEventPublisher fraudEventPublisher;
    private final ObjectMapper objectMapper;

    private static final Set<String> TEMP_EMAIL_DOMAINS = Set.of(
            "mailinator.com", "guerrillamail.com", "tempmail.com",
            "10minutemail.com", "throwaway.email", "yopmail.com",
            "sharklasers.com", "guerrillamailblock.com", "grr.la",
            "dispostable.com", "trashmail.com", "maildrop.cc"
    );

    /** Evaluates fraud risk for a new account by applying scoring rules and persists the resulting FraudRecord. */
    @Transactional
    public FraudRecord evaluateFraud(String accountId, String customerId,
                                      Double initialDeposit, String email) {
        log.info("Evaluating fraud for accountId: {}, customerId: {}", accountId, customerId);

        if (fraudRecordRepository.existsByAccountId(accountId)) {
            return fraudRecordRepository.findByAccountId(accountId)
                    .orElseThrow(() -> new RuntimeException("Fraud record not found for accountId: " + accountId));
        }

        double fraudScore = 0.0;
        List<String> riskFactors = new ArrayList<>();
        Map<String, Object> evaluationDetails = new HashMap<>();

        // Rule 1: High initial deposit > $50,000
        if (initialDeposit != null && initialDeposit > 50000.0) {
            fraudScore += 20.0;
            riskFactors.add("HIGH_INITIAL_DEPOSIT");
            evaluationDetails.put("highInitialDeposit", String.format("Deposit of $%.2f exceeds threshold", initialDeposit));
            log.debug("High initial deposit detected: {} for accountId: {}", initialDeposit, accountId);
        }

        // Rule 2: Temporary email domain check
        if (email != null && !email.isEmpty()) {
            String domain = email.substring(email.lastIndexOf('@') + 1).toLowerCase();
            if (TEMP_EMAIL_DOMAINS.contains(domain)) {
                fraudScore += 30.0;
                riskFactors.add("TEMP_EMAIL_DOMAIN");
                evaluationDetails.put("tempEmailDomain", "Email domain " + domain + " is associated with disposable addresses");
                log.debug("Temporary email detected: {} for accountId: {}", email, accountId);
            }
        }

        // Rule 3: Multiple accounts for same customer
        long accountCount = fraudRecordRepository.countByCustomerId(customerId);
        if (accountCount > 0) {
            fraudScore += 15.0;
            riskFactors.add("MULTIPLE_ACCOUNTS");
            evaluationDetails.put("multipleAccounts", "Customer has " + (accountCount + 1) + " accounts");
            log.debug("Multiple accounts detected for customerId: {}", customerId);
        }

        // Rule 4: Velocity check - simulated new account rate risk
        // In production, this would check account creation rate from Redis
        double velocityRisk = simulateVelocityCheck(customerId);
        if (velocityRisk > 0) {
            fraudScore += velocityRisk;
            riskFactors.add("HIGH_VELOCITY");
            evaluationDetails.put("velocityCheck", "Elevated account creation velocity detected");
        }

        // Rule 5: Geographic risk - simulated
        double geoRisk = simulateGeoRiskCheck(accountId);
        if (geoRisk > 0) {
            fraudScore += geoRisk;
            riskFactors.add("GEO_RISK");
            evaluationDetails.put("geoRisk", "Account originating from high-risk geographic region");
        }

        // Cap score at 100
        fraudScore = Math.min(100.0, fraudScore);

        // Determine fraud status
        FraudStatus fraudStatus;
        if (fraudScore <= 30.0) {
            fraudStatus = FraudStatus.CLEAN;
        } else if (fraudScore <= 60.0) {
            fraudStatus = FraudStatus.SUSPICIOUS;
        } else {
            fraudStatus = FraudStatus.FRAUDULENT;
        }

        log.info("Fraud evaluation complete for accountId: {} - score: {}, status: {}",
                accountId, fraudScore, fraudStatus);

        String detailsJson;
        try {
            detailsJson = objectMapper.writeValueAsString(evaluationDetails);
        } catch (Exception e) {
            detailsJson = evaluationDetails.toString();
        }

        FraudRecord fraudRecord = FraudRecord.builder()
                .fraudId("FRAUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .accountId(accountId)
                .customerId(customerId)
                .fraudScore(fraudScore)
                .fraudStatus(fraudStatus)
                .riskFactors(riskFactors)
                .initialDeposit(initialDeposit)
                .geoLocation(simulateGeoLocation())
                .evaluationDetails(detailsJson)
                .build();

        FraudRecord saved = fraudRecordRepository.save(fraudRecord);

        // Publish fraud-specific events based on status
        if (fraudStatus == FraudStatus.SUSPICIOUS) {
            try {
                fraudEventPublisher.publishFraudAlertRaisedEvent(new FraudAlertRaisedEvent(
                        UUID.randomUUID().toString(),
                        "FraudAlertRaised",
                        "ALERT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                        saved.getAccountId(),
                        saved.getCustomerId(),
                        "SUSPICIOUS_ACCOUNT_OPENING",
                        "MEDIUM",
                        "Account opening flagged as suspicious with fraud score: " + fraudScore,
                        Instant.now(),
                        "",
                        1
                ));
            } catch (Exception e) {
                log.error("Failed to publish FraudAlertRaisedEvent (SUSPICIOUS) for accountId: {}", accountId, e);
            }
        } else if (fraudStatus == FraudStatus.FRAUDULENT) {
            try {
                fraudEventPublisher.publishFraudAlertRaisedEvent(new FraudAlertRaisedEvent(
                        UUID.randomUUID().toString(),
                        "FraudAlertRaised",
                        "ALERT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                        saved.getAccountId(),
                        saved.getCustomerId(),
                        "SUSPICIOUS_ACCOUNT_OPENING",
                        "HIGH",
                        "Account opening flagged as fraudulent with fraud score: " + fraudScore,
                        Instant.now(),
                        "",
                        1
                ));
            } catch (Exception e) {
                log.error("Failed to publish FraudAlertRaisedEvent (FRAUDULENT) for accountId: {}", accountId, e);
            }

            try {
                fraudEventPublisher.publishFraudCaseCreatedEvent(new FraudCaseCreatedEvent(
                        UUID.randomUUID().toString(),
                        "FraudCaseCreated",
                        "CASE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                        saved.getAccountId(),
                        saved.getCustomerId(),
                        saved.getFraudScore(),
                        saved.getRiskFactors(),
                        "OPEN",
                        "",
                        Instant.now(),
                        "",
                        1
                ));
            } catch (Exception e) {
                log.error("Failed to publish FraudCaseCreatedEvent for accountId: {}", accountId, e);
            }
        }

        publishFraudResult(saved);
        return saved;
    }

    /** Simulates a velocity check returning a risk score if elevated account creation rate is detected. */
    private double simulateVelocityCheck(String customerId) {
        // Simulate velocity check: 10% chance of elevated velocity
        return Math.random() < 0.10 ? 10.0 : 0.0;
    }

    /** Simulates a geographic risk check returning a risk score if the account originates from a high-risk location. */
    private double simulateGeoRiskCheck(String accountId) {
        // Simulate geographic risk: 5% chance of high-risk location
        return Math.random() < 0.05 ? 10.0 : 0.0;
    }

    /** Returns a randomly selected simulated geographic location code for the fraud record. */
    private String simulateGeoLocation() {
        List<String> locations = List.of("US-CA", "US-NY", "US-TX", "US-FL", "GB-LDN", "DE-BER", "FR-PAR");
        return locations.get((int) (Math.random() * locations.size()));
    }

    /** Publishes the fraud evaluation result event to Kafka, logging any publishing errors without rethrowing. */
    private void publishFraudResult(FraudRecord fraudRecord) {
        try {
            fraudEventPublisher.publishFraudChecked(fraudRecord);
        } catch (Exception e) {
            log.error("Failed to publish fraud result for fraudId: {}", fraudRecord.getFraudId(), e);
        }
    }

    /** Retrieves the existing fraud assessment record for a given account identifier. */
    @Transactional(readOnly = true)
    public FraudRecord getFraudAssessment(String accountId) {
        return fraudRecordRepository.findByAccountId(accountId)
                .orElseThrow(() -> new RuntimeException("Fraud record not found for accountId: " + accountId));
    }

    /** Returns a paginated list of all fraud records stored in the system. */
    @Transactional(readOnly = true)
    public Page<FraudRecord> getAllFraudRecords(Pageable pageable) {
        return fraudRecordRepository.findAll(pageable);
    }

    /** Creates and persists a new fraud detection rule from the given request data. */
    @Transactional
    public FraudRule createFraudRule(FraudRuleRequest request) {
        FraudRule rule = FraudRule.builder()
                .ruleName(request.getRuleName())
                .ruleDescription(request.getRuleDescription())
                .ruleWeight(request.getRuleWeight())
                .isActive(request.isActive())
                .build();
        return fraudRuleRepository.save(rule);
    }

    /** Returns all currently active fraud detection rules available for evaluation. */
    @Transactional(readOnly = true)
    public List<FraudRule> getActiveRules() {
        return fraudRuleRepository.findByIsActiveTrue();
    }
}
