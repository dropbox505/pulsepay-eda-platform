package com.pulsepay.analytics.application.service;

import com.pulsepay.analytics.application.dto.AccountAnalyticsResponse;
import com.pulsepay.analytics.application.dto.CustomerJourneyResponse;
import com.pulsepay.analytics.application.dto.DashboardSummaryResponse;
import com.pulsepay.analytics.application.mapper.AnalyticsMapper;
import com.pulsepay.analytics.domain.model.AccountAnalytics;
import com.pulsepay.analytics.domain.model.CustomerJourney;
import com.pulsepay.analytics.domain.repository.AccountAnalyticsRepository;
import com.pulsepay.analytics.domain.repository.CustomerJourneyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Application service that orchestrates analytics query operations, including daily metrics, date-range reports, dashboard summaries, and customer journey lookups.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AnalyticsApplicationService {

    private final AccountAnalyticsRepository accountAnalyticsRepository;
    private final CustomerJourneyRepository customerJourneyRepository;
    private final AnalyticsMapper analyticsMapper;

    /** Returns the enriched analytics response for the given date, throwing NotFoundException if no record exists. */
    public AccountAnalyticsResponse getDailyAnalytics(LocalDate date) {
        log.debug("Fetching daily analytics for date: {}", date);
        AccountAnalytics analytics = accountAnalyticsRepository.findByDate(date)
                .orElseThrow(() -> new com.pulsepay.analytics.infrastructure.adapter.in.rest.NotFoundException(
                        "No analytics found for date: " + date));
        return enrichAccountAnalyticsResponse(analyticsMapper.toAccountAnalyticsResponse(analytics));
    }

    /** Returns enriched analytics responses for all dates in the specified inclusive range, validating that from is not after to. */
    public List<AccountAnalyticsResponse> getAnalyticsRange(LocalDate from, LocalDate to) {
        log.debug("Fetching analytics range from {} to {}", from, to);
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("'from' date must not be after 'to' date");
        }
        List<AccountAnalytics> analyticsList = accountAnalyticsRepository.findByDateBetween(from, to);
        return analyticsList.stream()
                .map(analyticsMapper::toAccountAnalyticsResponse)
                .map(this::enrichAccountAnalyticsResponse)
                .collect(Collectors.toList());
    }

    /** Aggregates all historical analytics data into a dashboard summary including totals, rates, and the last 7 days trend. */
    public DashboardSummaryResponse getDashboardSummary() {
        log.debug("Generating dashboard summary");
        List<AccountAnalytics> allAnalytics = accountAnalyticsRepository.findAll();

        long totalAccountsOpened = allAnalytics.stream()
                .mapToLong(a -> a.getTotalAccountsOpened() != null ? a.getTotalAccountsOpened() : 0L)
                .sum();
        long totalAccountsApproved = allAnalytics.stream()
                .mapToLong(a -> a.getTotalAccountsApproved() != null ? a.getTotalAccountsApproved() : 0L)
                .sum();
        long totalAccountsRejected = allAnalytics.stream()
                .mapToLong(a -> a.getTotalAccountsRejected() != null ? a.getTotalAccountsRejected() : 0L)
                .sum();
        long totalKycApproved = allAnalytics.stream()
                .mapToLong(a -> a.getTotalKycApproved() != null ? a.getTotalKycApproved() : 0L)
                .sum();
        long totalKycRejected = allAnalytics.stream()
                .mapToLong(a -> a.getTotalKycRejected() != null ? a.getTotalKycRejected() : 0L)
                .sum();
        long totalFraudDetected = allAnalytics.stream()
                .mapToLong(a -> a.getTotalFraudDetected() != null ? a.getTotalFraudDetected() : 0L)
                .sum();

        // Calculate overall average deposit amount
        BigDecimal totalDeposit = allAnalytics.stream()
                .map(a -> a.getTotalDepositAmount() != null ? a.getTotalDepositAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal averageDepositAmount = totalAccountsOpened > 0
                ? totalDeposit.divide(BigDecimal.valueOf(totalAccountsOpened), 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // Last 7 days trend
        LocalDate today = LocalDate.now();
        LocalDate sevenDaysAgo = today.minusDays(6);
        List<AccountAnalyticsResponse> last7DaysTrend = accountAnalyticsRepository
                .findByDateBetween(sevenDaysAgo, today)
                .stream()
                .map(analyticsMapper::toAccountAnalyticsResponse)
                .map(this::enrichAccountAnalyticsResponse)
                .collect(Collectors.toList());

        // KYC approval rate
        long totalKycProcessed = totalKycApproved + totalKycRejected;
        double kycApprovalRate = totalKycProcessed > 0
                ? (double) totalKycApproved / totalKycProcessed * 100.0
                : 0.0;

        // Fraud rate
        double fraudRate = totalAccountsOpened > 0
                ? (double) totalFraudDetected / totalAccountsOpened * 100.0
                : 0.0;

        return DashboardSummaryResponse.builder()
                .totalAccountsOpened(totalAccountsOpened)
                .totalAccountsApproved(totalAccountsApproved)
                .totalAccountsRejected(totalAccountsRejected)
                .totalKycApproved(totalKycApproved)
                .totalKycRejected(totalKycRejected)
                .totalFraudDetected(totalFraudDetected)
                .averageDepositAmount(averageDepositAmount)
                .last7DaysTrend(last7DaysTrend)
                .kycApprovalRate(kycApprovalRate)
                .fraudRate(fraudRate)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    /** Returns the enriched customer journey response for the given account, throwing NotFoundException if none exists. */
    public CustomerJourneyResponse getCustomerJourney(String accountId) {
        log.debug("Fetching customer journey for accountId: {}", accountId);
        CustomerJourney journey = customerJourneyRepository.findByAccountId(accountId)
                .orElseThrow(() -> new com.pulsepay.analytics.infrastructure.adapter.in.rest.NotFoundException(
                        "No customer journey found for accountId: " + accountId));
        return enrichCustomerJourneyResponse(analyticsMapper.toCustomerJourneyResponse(journey));
    }

    /** Computes and sets the account conversion rate on the response before returning it. */
    private AccountAnalyticsResponse enrichAccountAnalyticsResponse(AccountAnalyticsResponse response) {
        if (response.getTotalAccountsOpened() != null && response.getTotalAccountsOpened() > 0
                && response.getTotalAccountsApproved() != null) {
            double conversionRate = (double) response.getTotalAccountsApproved() / response.getTotalAccountsOpened() * 100.0;
            response.setConversionRate(conversionRate);
        } else {
            response.setConversionRate(0.0);
        }
        return response;
    }

    /** Computes and sets the average step duration on the response based on the number of completed journey steps. */
    private CustomerJourneyResponse enrichCustomerJourneyResponse(CustomerJourneyResponse response) {
        if (response.getTotalDurationMs() != null && response.getTotalDurationMs() > 0) {
            // Count completed steps to calculate average step duration
            int completedSteps = 0;
            if (response.getAccountCreated() != null) completedSteps++;
            if (response.getKycCompleted() != null) completedSteps++;
            if (response.getFraudChecked() != null) completedSteps++;
            if (response.getNotificationSent() != null) completedSteps++;
            if (response.getJourneyCompleted() != null) completedSteps++;

            long avgStepDuration = completedSteps > 0
                    ? response.getTotalDurationMs() / completedSteps
                    : 0L;
            response.setAverageStepDurationMs(avgStepDuration);
        } else {
            response.setAverageStepDurationMs(0L);
        }
        return response;
    }
}
