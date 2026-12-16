package com.pulsepay.account.saga;

import com.pulsepay.account.entity.*;
import com.pulsepay.account.events.SagaAccountOpeningCompletedEvent;
import com.pulsepay.account.events.SagaAccountOpeningFailedEvent;
import com.pulsepay.account.exception.SagaException;
import com.pulsepay.account.interfaces.AccountRepository;
import com.pulsepay.account.interfaces.EventPublisher;
import com.pulsepay.account.interfaces.SagaRepository;
import com.pulsepay.account.kafka.producer.KafkaEventPublisher;
import com.pulsepay.events.config.KafkaTopics;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Saga orchestrator managing the KYC verification, fraud check, and account activation workflow for new accounts.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AccountOpeningSaga {

    private static final double FRAUD_SCORE_THRESHOLD = 0.7;

    private final SagaRepository sagaRepository;
    private final AccountRepository accountRepository;
    private final EventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final KafkaEventPublisher kafkaEventPublisher;

    /**
     * Starts the account opening saga for the given account.
     */
    @Transactional
    public void start(String accountId) {
        log.info("Starting AccountOpeningSaga for accountId: {}", accountId);

        String sagaId = "SAGA-" + UUID.randomUUID().toString();

        AccountSaga saga = AccountSaga.builder()
            .sagaId(sagaId)
            .accountId(accountId)
            .sagaState(SagaState.STARTED)
            .deadlineAt(LocalDateTime.now().plusMinutes(30))
            .build();

        sagaRepository.save(saga);

        // Transition to KYC_PENDING and trigger KYC check
        saga.setSagaState(SagaState.KYC_PENDING);
        sagaRepository.save(saga);

        // Publish KYC initiation event
        publishKycInitiationEvent(accountId);

        log.info("Saga {} started for account {} - waiting for KYC completion", sagaId, accountId);
    }

    /**
     * Handles KYC completion event.
     */
    @Transactional
    public void onKycCompleted(String accountId, KycStatus kycStatus, String reason) {
        log.info("KYC completed for accountId: {} with status: {}", accountId, kycStatus);

        AccountSaga saga = sagaRepository.findByAccountId(accountId)
            .orElseThrow(() -> new SagaException("No saga found for accountId: " + accountId));

        validateSagaTransition(saga, SagaState.KYC_PENDING, SagaState.KYC_COMPLETED);

        if (kycStatus == KycStatus.REJECTED) {
            log.warn("KYC rejected for account: {}. Reason: {}", accountId, reason);
            handleKycRejection(saga, accountId, reason);
            return;
        }

        // Update customer KYC status
        accountRepository.findByAccountId(accountId).ifPresent(account -> {
            account.getCustomer().setKycStatus(kycStatus);
        });

        // Transition to FRAUD_PENDING and trigger fraud check
        saga.setSagaState(SagaState.KYC_COMPLETED);
        sagaRepository.save(saga);

        saga.setSagaState(SagaState.FRAUD_PENDING);
        sagaRepository.save(saga);

        publishFraudCheckEvent(accountId);
        log.info("KYC approved for account {}. Initiating fraud check.", accountId);
    }

    /**
     * Handles fraud check completion event.
     */
    @Transactional
    public void onFraudChecked(String accountId, double fraudScore, boolean isFraudulent) {
        log.info("Fraud check completed for accountId: {}. Score: {}, Fraudulent: {}",
            accountId, fraudScore, isFraudulent);

        AccountSaga saga = sagaRepository.findByAccountId(accountId)
            .orElseThrow(() -> new SagaException("No saga found for accountId: " + accountId));

        validateSagaTransition(saga, SagaState.FRAUD_PENDING, SagaState.FRAUD_CHECKED);

        if (isFraudulent || fraudScore >= FRAUD_SCORE_THRESHOLD) {
            log.warn("Fraud detected for account: {}. Score: {}", accountId, fraudScore);
            handleFraudDetected(saga, accountId, fraudScore);
            return;
        }

        saga.setSagaState(SagaState.FRAUD_CHECKED);
        sagaRepository.save(saga);

        // Activate the account
        activateAccount(accountId, saga);
    }

    /**
     * Handles saga failure with compensation.
     */
    @Transactional
    public void onFailure(String accountId, String reason) {
        log.error("Saga failure for accountId: {}. Reason: {}", accountId, reason);

        AccountSaga saga = sagaRepository.findByAccountId(accountId)
            .orElseThrow(() -> new SagaException("No saga found for accountId: " + accountId));

        saga.setSagaState(SagaState.COMPENSATING);
        try {
            Map<String, String> compensationData = new HashMap<>();
            compensationData.put("reason", reason);
            compensationData.put("accountId", accountId);
            compensationData.put("failedAt", java.time.LocalDateTime.now().toString());
            saga.setCompensationData(objectMapper.writeValueAsString(compensationData));
        } catch (Exception e) {
            log.error("Failed to serialize compensation data", e);
        }
        sagaRepository.save(saga);

        // Compensation: close the account
        performCompensation(accountId, reason);

        saga.setSagaState(SagaState.FAILED);
        sagaRepository.save(saga);

        publishSagaFailedKafkaEvent(saga, accountId, reason, "COMPLETED");
    }

    /** Sets the account status to ACTIVE, sends the activation notification, and marks the saga as COMPLETED. */
    private void activateAccount(String accountId, AccountSaga saga) {
        accountRepository.findByAccountId(accountId).ifPresent(account -> {
            account.setAccountStatus(AccountStatus.ACTIVE);
            accountRepository.save(account);
            log.info("Account {} activated successfully", accountId);
        });

        saga.setSagaState(SagaState.NOTIFICATION_SENT);
        sagaRepository.save(saga);

        publishAccountActivationNotification(accountId);

        saga.setSagaState(SagaState.COMPLETED);
        sagaRepository.save(saga);

        // Publish saga completed event
        try {
            Account account = accountRepository.findByAccountId(accountId).orElse(null);
            String customerId = account != null && account.getCustomer() != null
                ? account.getCustomer().getCustomerId() : "UNKNOWN";
            String accountNumber = account != null ? account.getAccountNumber() : "UNKNOWN";
            String kycStatus = account != null && account.getCustomer() != null
                && account.getCustomer().getKycStatus() != null
                ? account.getCustomer().getKycStatus().name() : "APPROVED";

            SagaAccountOpeningCompletedEvent completedEvent = new SagaAccountOpeningCompletedEvent(
                UUID.randomUUID().toString(),
                "SAGA_ACCOUNT_OPENING_COMPLETED",
                saga.getSagaId(),
                accountId,
                customerId,
                accountNumber,
                kycStatus,
                "CLEARED",
                0L,
                Instant.now(),
                Instant.now(),
                UUID.randomUUID().toString(),
                1
            );
            kafkaEventPublisher.publishSagaCompletedEvent(completedEvent);
        } catch (Exception e) {
            log.warn("Failed to publish SagaAccountOpeningCompletedEvent for accountId: {}", accountId, e);
        }

        log.info("AccountOpeningSaga completed successfully for accountId: {}", accountId);
    }

    /** Triggers compensation for a KYC rejection by closing the account and failing the saga. */
    private void handleKycRejection(AccountSaga saga, String accountId, String reason) {
        saga.setSagaState(SagaState.COMPENSATING);
        sagaRepository.save(saga);

        String failureReason = "KYC rejected: " + reason;
        performCompensation(accountId, failureReason);

        saga.setSagaState(SagaState.FAILED);
        sagaRepository.save(saga);

        publishSagaFailedKafkaEvent(saga, accountId, failureReason, "COMPLETED");
    }

    /** Triggers compensation for a fraud detection result by closing the account and failing the saga. */
    private void handleFraudDetected(AccountSaga saga, String accountId, double fraudScore) {
        saga.setSagaState(SagaState.COMPENSATING);
        sagaRepository.save(saga);

        String failureReason = "Fraud detected with score: " + fraudScore;
        performCompensation(accountId, failureReason);

        saga.setSagaState(SagaState.FAILED);
        sagaRepository.save(saga);

        publishSagaFailedKafkaEvent(saga, accountId, failureReason, "COMPLETED");
    }

    /** Closes the account as a compensating transaction and publishes a compensation event. */
    private void performCompensation(String accountId, String reason) {
        log.info("Performing compensation for account: {}. Reason: {}", accountId, reason);
        accountRepository.findByAccountId(accountId).ifPresent(account -> {
            account.setAccountStatus(AccountStatus.CLOSED);
            accountRepository.save(account);
            log.info("Account {} closed as part of compensation", accountId);
        });

        // Publish compensation event
        publishCompensationEvent(accountId, reason);
    }

    /** Publishes a KYC initiation event to the banking KYC topic to trigger the KYC verification workflow. */
    private void publishKycInitiationEvent(String accountId) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("accountId", accountId);
            event.put("eventType", "KYC_INITIATION_REQUESTED");
            event.put("timestamp", java.time.LocalDateTime.now().toString());
            eventPublisher.publish("banking.kyc.initiation", accountId, event);
        } catch (Exception e) {
            log.error("Failed to publish KYC initiation event for account: {}", accountId, e);
        }
    }

    /** Publishes a fraud check request event to the banking fraud check topic. */
    private void publishFraudCheckEvent(String accountId) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("accountId", accountId);
            event.put("eventType", "FRAUD_CHECK_REQUESTED");
            event.put("timestamp", java.time.LocalDateTime.now().toString());
            eventPublisher.publish("banking.fraud.check", accountId, event);
        } catch (Exception e) {
            log.error("Failed to publish fraud check event for account: {}", accountId, e);
        }
    }

    /** Publishes an account activation notification event to the notifications topic. */
    private void publishAccountActivationNotification(String accountId) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("accountId", accountId);
            event.put("eventType", "ACCOUNT_ACTIVATED");
            event.put("timestamp", java.time.LocalDateTime.now().toString());
            eventPublisher.publish(KafkaTopics.NOTIFICATION_ACCOUNT, accountId, event);
        } catch (Exception e) {
            log.error("Failed to publish account activation notification for account: {}", accountId, e);
        }
    }

    /** Publishes an account opening cancellation event to the compensation topic. */
    private void publishCompensationEvent(String accountId, String reason) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("accountId", accountId);
            event.put("eventType", "ACCOUNT_OPENING_CANCELLED");
            event.put("reason", reason);
            event.put("timestamp", java.time.LocalDateTime.now().toString());
            eventPublisher.publish(KafkaTopics.ACCOUNT_COMPENSATION, accountId, event);
        } catch (Exception e) {
            log.error("Failed to publish compensation event for account: {}", accountId, e);
        }
    }

    /** Guards against invalid saga state transitions and throws if the saga is already in a terminal state. */
    private void validateSagaTransition(AccountSaga saga, SagaState expected, SagaState next) {
        if (saga.getSagaState() == SagaState.COMPLETED || saga.getSagaState() == SagaState.FAILED) {
            throw new SagaException("Saga is already in terminal state: " + saga.getSagaState());
        }
        if (saga.getSagaState() != expected) {
            log.warn("Unexpected saga state: {} for account: {}. Expected: {}",
                saga.getSagaState(), saga.getAccountId(), expected);
            throw new SagaException("Invalid saga transition from " + saga.getSagaState()
                    + " for account " + saga.getAccountId() + "; expected " + expected);
        }
        if (saga.getDeadlineAt() != null && saga.getDeadlineAt().isBefore(LocalDateTime.now())) {
            throw new SagaException("Saga deadline exceeded: " + saga.getSagaId());
        }
    }

    /** Recovers sagas that missed KYC or fraud deadlines and moves them to compensation. */
    @Scheduled(fixedDelayString = "${saga.recovery-delay-ms:60000}")
    @Transactional
    public void recoverExpiredSagas() {
        List<AccountSaga> expired = sagaRepository.findExpired(
                List.of(SagaState.KYC_PENDING, SagaState.FRAUD_PENDING,
                        SagaState.NOTIFICATION_SENT, SagaState.COMPENSATING),
                LocalDateTime.now());
        for (AccountSaga saga : expired) {
            if (saga.getRetryCount() == null) {
                saga.setRetryCount(0);
            }
            saga.setRetryCount(saga.getRetryCount() + 1);
            saga.setLastError("Saga deadline exceeded");
            if (saga.getRetryCount() >= 5) {
                saga.setSagaState(SagaState.COMPENSATING);
                performCompensation(saga.getAccountId(), "Saga deadline exceeded");
                saga.setSagaState(SagaState.FAILED);
            }
            saga.setDeadlineAt(LocalDateTime.now().plusMinutes(30));
            sagaRepository.save(saga);
        }
    }

    /** Publishes a SagaAccountOpeningFailedEvent to Kafka to signal downstream systems of the failure. */
    private void publishSagaFailedKafkaEvent(AccountSaga saga, String accountId,
                                              String failureReason, String compensationStatus) {
        try {
            Account account = accountRepository.findByAccountId(accountId).orElse(null);
            String customerId = account != null && account.getCustomer() != null
                ? account.getCustomer().getCustomerId() : "UNKNOWN";

            SagaAccountOpeningFailedEvent failedEvent = new SagaAccountOpeningFailedEvent(
                UUID.randomUUID().toString(),
                "SAGA_ACCOUNT_OPENING_FAILED",
                saga.getSagaId(),
                accountId,
                customerId,
                failureReason,
                java.time.LocalDateTime.now().toString(),
                compensationStatus,
                Instant.now(),
                UUID.randomUUID().toString(),
                1
            );
            kafkaEventPublisher.publishSagaFailedEvent(failedEvent);
        } catch (Exception e) {
            log.warn("Failed to publish SagaAccountOpeningFailedEvent for accountId: {}", accountId, e);
        }
    }
}
