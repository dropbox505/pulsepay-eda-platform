package com.pulsepay.fraud.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pulsepay.fraud.entity.FraudRecord;
import com.pulsepay.fraud.entity.FraudStatus;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for database access operations on {@link FraudRecord} entities.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface FraudRecordRepository extends JpaRepository<FraudRecord, UUID> {
    /** Retrieves a fraud record by its associated account identifier. */
    Optional<FraudRecord> findByAccountId(String accountId);

    /** Retrieves a fraud record by its unique fraud identifier. */
    Optional<FraudRecord> findByFraudId(String fraudId);

    /** Returns true if a fraud record already exists for the given account identifier. */
    boolean existsByAccountId(String accountId);

    /** Counts all fraud records associated with a given customer identifier. */
    long countByCustomerId(String customerId);

    /** Returns a paginated list of fraud records matching the given fraud status. */
    Page<FraudRecord> findByFraudStatus(FraudStatus fraudStatus, Pageable pageable);
}
