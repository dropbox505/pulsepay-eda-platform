package com.pulsepay.user.repository;

import com.pulsepay.user.entity.KafkaDltMessage;
import com.pulsepay.user.enums.DltMessageStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface KafkaDltMessageRepository extends JpaRepository<KafkaDltMessage, UUID> {

    Optional<KafkaDltMessage> findByEventIdAndDltTopic(String eventId, String dltTopic);

    long countByStatus(DltMessageStatus status);

    @Query(value = """
            SELECT *
            FROM kafka_dlt_messages
            WHERE status IN ('PENDING', 'RETRYING')
              AND next_retry_at <= :now
              AND retry_count < max_retries
            ORDER BY next_retry_at ASC, created_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<KafkaDltMessage> findEligibleForRetry(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize);
}
