package com.pulsepay.account.repository;

import com.pulsepay.account.entity.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
    Optional<ProcessedEvent> findByConsumerAndEventId(String consumer, String eventId);
}
