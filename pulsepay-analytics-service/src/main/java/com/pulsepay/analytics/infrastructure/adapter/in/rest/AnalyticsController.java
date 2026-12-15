package com.pulsepay.analytics.infrastructure.adapter.in.rest;

import com.pulsepay.analytics.application.dto.AccountAnalyticsResponse;
import com.pulsepay.analytics.application.dto.CustomerJourneyResponse;
import com.pulsepay.analytics.application.dto.DashboardSummaryResponse;
import com.pulsepay.analytics.application.service.AnalyticsApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * REST controller that exposes analytics query endpoints for daily metrics, date ranges, dashboard summaries, and customer journeys.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
@Tag(name = "Analytics", description = "Analytics and Customer Journey API")
public class AnalyticsController {

    private final AnalyticsApplicationService analyticsApplicationService;

    /** Returns the aggregated account analytics record for the specified date. */
    @GetMapping("/daily/{date}")
    @Operation(summary = "Get daily analytics for a specific date")
    public ResponseEntity<AccountAnalyticsResponse> getDailyAnalytics(
            @Parameter(description = "Date in ISO format (yyyy-MM-dd)")
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        log.info("GET /api/v1/analytics/daily/{}", date);
        AccountAnalyticsResponse response = analyticsApplicationService.getDailyAnalytics(date);
        return ResponseEntity.ok(response);
    }

    /** Returns a list of analytics records for each date in the specified inclusive range. */
    @GetMapping("/range")
    @Operation(summary = "Get analytics for a date range")
    public ResponseEntity<List<AccountAnalyticsResponse>> getAnalyticsRange(
            @Parameter(description = "Start date in ISO format (yyyy-MM-dd)")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "End date in ISO format (yyyy-MM-dd)")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        log.info("GET /api/v1/analytics/range?from={}&to={}", from, to);
        List<AccountAnalyticsResponse> response = analyticsApplicationService.getAnalyticsRange(from, to);
        return ResponseEntity.ok(response);
    }

    /** Returns a dashboard summary with all-time aggregated totals and the last 7 days trend data. */
    @GetMapping("/dashboard")
    @Operation(summary = "Get dashboard summary with all-time totals and last 7 days trend")
    public ResponseEntity<DashboardSummaryResponse> getDashboardSummary() {
        log.info("GET /api/v1/analytics/dashboard");
        DashboardSummaryResponse response = analyticsApplicationService.getDashboardSummary();
        return ResponseEntity.ok(response);
    }

    /** Returns the full customer onboarding journey details for the specified account. */
    @GetMapping("/journey/{accountId}")
    @Operation(summary = "Get customer journey details for a specific account")
    public ResponseEntity<CustomerJourneyResponse> getCustomerJourney(
            @Parameter(description = "Account ID")
            @PathVariable String accountId) {
        log.info("GET /api/v1/analytics/journey/{}", accountId);
        CustomerJourneyResponse response = analyticsApplicationService.getCustomerJourney(accountId);
        return ResponseEntity.ok(response);
    }
}
