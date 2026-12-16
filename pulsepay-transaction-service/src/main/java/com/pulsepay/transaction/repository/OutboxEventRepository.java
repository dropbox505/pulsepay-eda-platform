package com.pulsepay.transaction.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import com.pulsepay.transaction.entity.OutboxEvent;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for managing OutboxEvent entities used in the transactional outbox pattern.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /** Retrieves all unpublished outbox events ordered by creation time for sequential processing. */
    List<OutboxEvent> findByPublishedFalseOrderByCreatedAtAsc();

    /** Retrieves unpublished outbox events that have not yet exceeded the maximum retry count. */
    List<OutboxEvent> findByPublishedFalseAndRetryCountLessThan(int maxRetries);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(value = "SELECT * FROM outbox_events WHERE published = false AND retry_count < :maxRetries ORDER BY created_at ASC LIMIT 100 FOR UPDATE SKIP LOCKED", nativeQuery = true)
    List<OutboxEvent> findPendingEventsForUpdate(@Param("maxRetries") int maxRetries);

    @org.springframework.data.jpa.repository.Modifying
    @Query("DELETE FROM OutboxEvent o WHERE o.published = true AND o.publishedAt < :cutoff")
    void deletePublishedEventsBefore(@Param("cutoff") java.time.Instant cutoff);
}
