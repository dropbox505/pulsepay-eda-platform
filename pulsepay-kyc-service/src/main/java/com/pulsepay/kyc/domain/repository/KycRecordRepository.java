package com.pulsepay.kyc.domain.repository;

import com.pulsepay.kyc.domain.model.KycRecord;
import com.pulsepay.kyc.domain.model.KycStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository providing database access operations for KYC records.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface KycRecordRepository extends JpaRepository<KycRecord, UUID> {
    /** Finds a KYC record by the associated account identifier. */
    Optional<KycRecord> findByAccountId(String accountId);
    /** Finds a KYC record by its unique KYC identifier. */
    Optional<KycRecord> findByKycId(String kycId);
    /** Returns true if a KYC record already exists for the given account identifier. */
    boolean existsByAccountId(String accountId);
    /** Retrieves a paginated list of KYC records matching the specified KYC status. */
    Page<KycRecord> findByKycStatus(KycStatus kycStatus, Pageable pageable);
}
