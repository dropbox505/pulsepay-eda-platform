package com.pulsepay.kyc.application.service;

import com.pulsepay.kyc.domain.event.KycDocumentUploadedEvent;
import com.pulsepay.kyc.domain.event.KycInitiatedEvent;
import com.pulsepay.kyc.domain.event.KycManualReviewRequestedEvent;
import com.pulsepay.kyc.domain.model.*;
import com.pulsepay.kyc.domain.repository.KycRecordRepository;
import com.pulsepay.kyc.infrastructure.adapter.out.messaging.KycEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Application service orchestrating KYC business logic including initiation, document submission, verification, and manual review.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KycApplicationService {

    private final KycRecordRepository kycRecordRepository;
    private final KycEventPublisher kycEventPublisher;

    /** Initiates a new KYC record for the given account and customer, or returns the existing one if already present. */
    @Transactional
    public KycRecord initiateKyc(String accountId, String customerId, String customerName, String email) {
        log.info("Initiating KYC for accountId: {}, customerId: {}", accountId, customerId);

        if (kycRecordRepository.existsByAccountId(accountId)) {
            return kycRecordRepository.findByAccountId(accountId)
                    .orElseThrow(() -> new RuntimeException("KYC record not found for accountId: " + accountId));
        }

        KycRecord kycRecord = KycRecord.builder()
                .kycId("KYC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .accountId(accountId)
                .customerId(customerId)
                .customerName(customerName)
                .email(email)
                .kycStatus(KycStatus.PENDING)
                .riskScore(0)
                .build();

        KycRecord saved = kycRecordRepository.save(kycRecord);
        log.info("KYC record created with kycId: {}", saved.getKycId());

        try {
            kycEventPublisher.publishKycInitiatedEvent(new KycInitiatedEvent(
                    UUID.randomUUID().toString(),
                    "KycInitiated",
                    saved.getKycId(),
                    saved.getAccountId(),
                    saved.getCustomerId(),
                    "SYSTEM",
                    Instant.now(),
                    "",
                    1
            ));
        } catch (Exception e) {
            log.error("Failed to publish KycInitiatedEvent for kycId: {}", saved.getKycId(), e);
        }

        return saved;
    }

    /** Asynchronously runs all KYC verification steps and updates the final status of the KYC record. */
    @Async
    @Transactional
    public void performVerification(String kycId) {
        log.info("Starting verification process for kycId: {}", kycId);

        KycRecord kycRecord = kycRecordRepository.findByKycId(kycId)
                .orElseThrow(() -> new RuntimeException("KYC record not found: " + kycId));

        kycRecord.setKycStatus(KycStatus.IN_PROGRESS);
        kycRecordRepository.save(kycRecord);

        // Simulate async delay for processing
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        List<VerificationStep> steps = new ArrayList<>();
        int failedCount = 0;
        int riskScore = 10; // base score

        // Step 1: Document Check (90% pass rate)
        VerificationStep documentCheck = performStep(StepType.DOCUMENT_CHECK, 0.90);
        steps.add(documentCheck);
        kycRecord.addVerificationStep(documentCheck);
        if (documentCheck.getStatus() == StepStatus.FAILED) {
            failedCount++;
            riskScore += 30;
        }

        // Step 2: Identity Verification (95% pass rate)
        VerificationStep identityVerification = performStep(StepType.IDENTITY_VERIFICATION, 0.95);
        steps.add(identityVerification);
        kycRecord.addVerificationStep(identityVerification);
        if (identityVerification.getStatus() == StepStatus.FAILED) {
            failedCount++;
            riskScore += 25;
        }

        // Step 3: Address Verification (98% pass rate)
        VerificationStep addressVerification = performStep(StepType.ADDRESS_VERIFICATION, 0.98);
        steps.add(addressVerification);
        kycRecord.addVerificationStep(addressVerification);
        if (addressVerification.getStatus() == StepStatus.FAILED) {
            failedCount++;
            riskScore += 15;
        }

        // Step 4: Sanctions Check (99% pass rate)
        VerificationStep sanctionsCheck = performStep(StepType.SANCTIONS_CHECK, 0.99);
        steps.add(sanctionsCheck);
        kycRecord.addVerificationStep(sanctionsCheck);
        if (sanctionsCheck.getStatus() == StepStatus.FAILED) {
            failedCount++;
            riskScore += 50;
        }

        // Step 5: PEP Check (99.5% pass rate)
        VerificationStep pepCheck = performStep(StepType.PEP_CHECK, 0.995);
        steps.add(pepCheck);
        kycRecord.addVerificationStep(pepCheck);
        if (pepCheck.getStatus() == StepStatus.FAILED) {
            failedCount++;
            riskScore += 40;
        }

        // Add random variance to risk score
        riskScore += ThreadLocalRandom.current().nextInt(0, 10);
        riskScore = Math.min(100, riskScore);

        kycRecord.setRiskScore(riskScore);

        // Determine final status
        if (failedCount == 0) {
            kycRecord.setKycStatus(KycStatus.APPROVED);
            log.info("KYC approved for kycId: {} with risk score: {}", kycId, riskScore);
        } else if (sanctionsCheck.getStatus() == StepStatus.FAILED || pepCheck.getStatus() == StepStatus.FAILED) {
            kycRecord.setKycStatus(KycStatus.REJECTED);
            kycRecord.setRejectionReason("Failed sanctions or PEP check");
            log.warn("KYC rejected for kycId: {} - failed critical checks", kycId);
        } else if (failedCount >= 2) {
            kycRecord.setKycStatus(KycStatus.REJECTED);
            kycRecord.setRejectionReason("Failed multiple verification checks");
            log.warn("KYC rejected for kycId: {} - multiple failures", kycId);
        } else {
            kycRecord.setKycStatus(KycStatus.MANUAL_REVIEW);
            log.info("KYC sent to manual review for kycId: {}", kycId);
        }

        KycRecord updated = kycRecordRepository.save(kycRecord);
        publishKycResult(updated);
    }

    /** Simulates a single verification step with the given pass rate and returns the resulting VerificationStep. */
    private VerificationStep performStep(StepType stepType, double passRate) {
        boolean passed = ThreadLocalRandom.current().nextDouble() < passRate;

        return VerificationStep.builder()
                .stepType(stepType)
                .status(passed ? StepStatus.PASSED : StepStatus.FAILED)
                .result(passed
                        ? stepType.name() + " completed successfully"
                        : stepType.name() + " failed - manual review required")
                .completedAt(LocalDateTime.now())
                .build();
    }

    /** Publishes the KYC completion event for the given record, logging errors without re-throwing. */
    private void publishKycResult(KycRecord kycRecord) {
        try {
            kycEventPublisher.publishKycCompleted(kycRecord);
        } catch (Exception e) {
            log.error("Failed to publish KYC result for kycId: {}", kycRecord.getKycId(), e);
        }
    }

    /** Retrieves the KYC record for the specified account identifier in a read-only transaction. */
    @Transactional(readOnly = true)
    public KycRecord getKycStatus(String accountId) {
        return kycRecordRepository.findByAccountId(accountId)
                .orElseThrow(() -> new RuntimeException("KYC record not found for accountId: " + accountId));
    }

    /** Approves a KYC record currently in MANUAL_REVIEW status and publishes the relevant events. */
    @Transactional
    public KycRecord approveManualReview(String kycId, String reviewedBy) {
        KycRecord kycRecord = kycRecordRepository.findByKycId(kycId)
                .orElseThrow(() -> new RuntimeException("KYC record not found: " + kycId));

        if (kycRecord.getKycStatus() != KycStatus.MANUAL_REVIEW) {
            throw new IllegalStateException("KYC record is not in MANUAL_REVIEW status");
        }

        // Publish KycManualReviewRequestedEvent before changing status (status was MANUAL_REVIEW)
        if (kycRecord.getKycStatus() == KycStatus.MANUAL_REVIEW) {
            try {
                kycEventPublisher.publishKycManualReviewRequestedEvent(new KycManualReviewRequestedEvent(
                        UUID.randomUUID().toString(),
                        "KycManualReviewRequested",
                        kycRecord.getKycId(),
                        kycRecord.getAccountId(),
                        kycRecord.getCustomerId(),
                        "MANUAL_REVIEW_REQUIRED",
                        reviewedBy,
                        "MEDIUM",
                        Instant.now(),
                        "",
                        1
                ));
            } catch (Exception e) {
                log.error("Failed to publish KycManualReviewRequestedEvent for kycId: {}", kycId, e);
            }
        }

        kycRecord.setKycStatus(KycStatus.APPROVED);
        kycRecord.setReviewedBy(reviewedBy);
        kycRecord.setReviewedAt(LocalDateTime.now());

        KycRecord updated = kycRecordRepository.save(kycRecord);
        publishKycResult(updated);
        return updated;
    }

    /** Associates the uploaded document with the specified KYC record and publishes a document-uploaded event. */
    @Transactional
    public KycRecord submitDocument(String kycId, String documentType, String documentUrl) {
        log.info("Submitting document for kycId: {}, documentType: {}", kycId, documentType);

        KycRecord kycRecord = kycRecordRepository.findByKycId(kycId)
                .orElseThrow(() -> new RuntimeException("KYC record not found: " + kycId));

        kycRecord.setDocumentType(documentType);
        kycRecord.setDocumentImageUrl(documentUrl);

        KycRecord updated = kycRecordRepository.save(kycRecord);

        try {
            kycEventPublisher.publishKycDocumentUploadedEvent(new KycDocumentUploadedEvent(
                    UUID.randomUUID().toString(),
                    "KycDocumentUploaded",
                    updated.getKycId(),
                    updated.getAccountId(),
                    updated.getCustomerId(),
                    documentType,
                    documentUrl,
                    Instant.now(),
                    Instant.now(),
                    "",
                    1
            ));
        } catch (Exception e) {
            log.error("Failed to publish KycDocumentUploadedEvent for kycId: {}", kycId, e);
        }

        return updated;
    }

    /** Returns a paginated list of all KYC records in a read-only transaction. */
    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<KycRecord> getAllKycRecords(
            org.springframework.data.domain.Pageable pageable) {
        return kycRecordRepository.findAll(pageable);
    }
}
