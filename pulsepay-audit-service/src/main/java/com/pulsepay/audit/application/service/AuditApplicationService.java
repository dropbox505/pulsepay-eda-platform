package com.pulsepay.audit.application.service;

import com.pulsepay.audit.domain.model.AuditLog;
import com.pulsepay.audit.domain.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Application service orchestrating business logic for creating, querying, and verifying audit log records.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AuditApplicationService {

    private final AuditLogRepository auditLogRepository;
    private final ChecksumService checksumService;

    /**
     * Persist an immutable audit log record. Guards against duplicate writes using the
     * auditId (idempotency is also handled upstream via Redis in the consumer, but this
     * provides a final database-level guard).
     *
     * @param auditLog the audit log to persist
     * @return the saved entity (with generated id and createdAt)
     * @throws IllegalStateException if a record with the same auditId already exists
     */
    @Transactional
    public AuditLog createAuditLog(AuditLog auditLog) {
        if (auditLogRepository.existsByAuditId(auditLog.getAuditId())) {
            log.warn("Duplicate audit log detected for auditId: {} — skipping", auditLog.getAuditId());
            throw new IllegalStateException(
                    "Audit log already exists for auditId: " + auditLog.getAuditId());
        }
        AuditLog saved = auditLogRepository.save(auditLog);
        log.debug("Audit log created: auditId={}, eventType={}, aggregateId={}",
                saved.getAuditId(), saved.getEventType(), saved.getAggregateId());
        return saved;
    }

    /**
     * Returns a paginated audit trail for the given aggregate (e.g., account).
     */
    public Page<AuditLog> getAuditLogs(String aggregateId, Pageable pageable) {
        log.debug("Fetching audit logs for aggregateId={}", aggregateId);
        return auditLogRepository.findByAggregateId(aggregateId, pageable);
    }

    /**
     * Returns audit logs created within the specified date/time range.
     */
    public Page<AuditLog> getAuditLogsByDateRange(LocalDateTime from, LocalDateTime to, Pageable pageable) {
        log.debug("Fetching audit logs between {} and {}", from, to);
        return auditLogRepository.findByCreatedAtBetween(from, to, pageable);
    }

    /**
     * Looks up a single audit log by its application-level auditId.
     */
    public Optional<AuditLog> getAuditLogById(String auditId) {
        return auditLogRepository.findByAuditId(auditId);
    }

    /**
     * Verifies the integrity of a stored audit log by recalculating its SHA-256 checksum
     * and comparing it with the value persisted at write time.
     *
     * @param auditId the application-level identifier
     * @return true if the record has not been tampered with
     * @throws java.util.NoSuchElementException if no record exists for the given auditId
     */
    @Transactional
    public boolean verifyIntegrity(String auditId) {
        AuditLog auditLog = auditLogRepository.findByAuditId(auditId)
                .orElseThrow(() -> new java.util.NoSuchElementException(
                        "Audit log not found for auditId: " + auditId));

        boolean valid = checksumService.verifyChecksum(
                auditLog.getChecksum(),
                auditLog.getAuditId(),
                auditLog.getEventType(),
                auditLog.getAggregateId(),
                auditLog.getNewValue(),
                auditLog.getEventTimestamp() != null ? auditLog.getEventTimestamp().toString() : "");

        if (valid) {
            log.debug("Integrity check PASSED for auditId={}", auditId);
        } else {
            log.error("Integrity check FAILED for auditId={} — record may have been tampered with", auditId);
        }
        return valid;
    }
}
