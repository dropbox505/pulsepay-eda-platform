package com.pulsepay.analytics.domain.repository;

import com.pulsepay.analytics.domain.model.AccountAnalytics;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository providing database access operations for the AccountAnalytics aggregate.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface AccountAnalyticsRepository extends JpaRepository<AccountAnalytics, UUID> {

    /** Retrieves the analytics record for the given calendar date, if one exists. */
    Optional<AccountAnalytics> findByDate(LocalDate date);

    /** Retrieves all analytics records whose dates fall within the inclusive range [from, to]. */
    List<AccountAnalytics> findByDateBetween(LocalDate from, LocalDate to);

    /** Retrieves the analytics record matching the given unique analytics identifier, if one exists. */
    Optional<AccountAnalytics> findByAnalyticsId(String analyticsId);
}
