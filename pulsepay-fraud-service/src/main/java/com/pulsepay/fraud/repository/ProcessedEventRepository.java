package com.pulsepay.fraud.repository;

import com.pulsepay.fraud.entity.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
    Optional<ProcessedEvent> findByConsumerAndEventId(String consumer, String eventId);
}
