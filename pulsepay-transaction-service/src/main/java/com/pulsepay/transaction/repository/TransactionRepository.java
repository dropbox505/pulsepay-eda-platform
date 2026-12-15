package com.pulsepay.transaction.repository;

import com.pulsepay.transaction.domain.entity.Transaction;
import com.pulsepay.transaction.domain.enums.TransactionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository providing database access operations for Transaction entities.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    /** Retrieves a transaction by its idempotency key to support duplicate request detection. */
    Optional<Transaction> findByIdempotencyKey(UUID idempotencyKey);

    /** Retrieves a transaction by its unique human-readable reference number. */
    Optional<Transaction> findByReferenceNumber(String referenceNumber);

    /** Retrieves paginated transactions where the given account is the source, ordered by creation date descending. */
    Page<Transaction> findBySourceAccountIdOrderByCreatedAtDesc(UUID accountId, Pageable pageable);

    /** Retrieves paginated transactions where the given account is the target, ordered by creation date descending. */
    Page<Transaction> findByTargetAccountIdOrderByCreatedAtDesc(UUID accountId, Pageable pageable);

    /** Retrieves paginated transactions where the given account is either source or target, ordered by creation date descending. */
    Page<Transaction> findBySourceAccountIdOrTargetAccountIdOrderByCreatedAtDesc(
            UUID sourceId, UUID targetId, Pageable pageable);

    /** Retrieves all pending transactions scheduled before the given datetime for processing. */
    List<Transaction> findByStatusAndScheduledAtBefore(TransactionStatus status, Instant dateTime);

    /** Checks whether a transaction already exists for the given idempotency key. */
    boolean existsByIdempotencyKey(UUID idempotencyKey);

    /** Retrieves all transactions belonging to a specific bulk transfer batch. */
    List<Transaction> findByBulkTransactionId(UUID bulkId);
}
