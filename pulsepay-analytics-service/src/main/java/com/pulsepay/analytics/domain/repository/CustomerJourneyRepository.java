package com.pulsepay.analytics.domain.repository;

import com.pulsepay.analytics.domain.model.CustomerJourney;
import com.pulsepay.analytics.domain.model.JourneyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository providing database access operations for the CustomerJourney aggregate.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface CustomerJourneyRepository extends JpaRepository<CustomerJourney, UUID> {

    /** Retrieves the customer journey associated with the given account identifier, if one exists. */
    Optional<CustomerJourney> findByAccountId(String accountId);

    /** Retrieves all customer journeys for the given customer identifier. */
    List<CustomerJourney> findByCustomerId(String customerId);

    /** Retrieves all customer journeys that have reached the specified final status. */
    List<CustomerJourney> findByFinalStatus(JourneyStatus status);
}
