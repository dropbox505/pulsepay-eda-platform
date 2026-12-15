package com.pulsepay.transaction.repository;

import com.pulsepay.transaction.domain.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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
}
