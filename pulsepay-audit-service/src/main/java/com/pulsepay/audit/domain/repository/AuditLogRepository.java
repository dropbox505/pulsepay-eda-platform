package com.pulsepay.audit.domain.repository;

import com.pulsepay.audit.domain.model.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository providing database access operations for {@link AuditLog} records.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    /** Returns a paginated list of audit logs matching the given aggregate identifier. */
    Page<AuditLog> findByAggregateId(String aggregateId, Pageable pageable);

    /** Finds a single audit log by its application-level unique audit identifier. */
    Optional<AuditLog> findByAuditId(String auditId);

    /** Returns a paginated list of audit logs whose creation timestamp falls within the given range. */
    Page<AuditLog> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to, Pageable pageable);

    /** Returns a paginated list of audit logs filtered by the specified event type. */
    Page<AuditLog> findByEventType(String eventType, Pageable pageable);

    /** Returns true if an audit log already exists for the given audit identifier (idempotency guard). */
    boolean existsByAuditId(String auditId);
}
