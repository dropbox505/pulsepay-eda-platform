package com.pulsepay.analytics.controller;

import com.pulsepay.analytics.controller.AnalyticsController;
import com.pulsepay.analytics.dto.AccountAnalyticsResponse;
import com.pulsepay.analytics.dto.CustomerJourneyResponse;
import com.pulsepay.analytics.dto.DashboardSummaryResponse;
import com.pulsepay.analytics.exception.NotFoundException;
import com.pulsepay.analytics.service.AnalyticsApplicationService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AnalyticsController.class)
@Import(com.pulsepay.analytics.config.SecurityConfig.class)
@DisplayName("AnalyticsController Web Layer Tests")
@WithMockUser(roles = "ADMIN")
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnalyticsApplicationService analyticsApplicationService;

    private static final String BASE_URL = "/api/v1/analytics";
    private static final String ACCOUNT_ID = "ACC-001";

    // -------------------------------------------------------------------------
    // Helper factories
    // -------------------------------------------------------------------------

    private AccountAnalyticsResponse buildAnalyticsResponse() {
        AccountAnalyticsResponse response = new AccountAnalyticsResponse();
        response.setAnalyticsId("ANALYTICS-001");
        response.setDate(LocalDate.of(2024, 6, 15));
        response.setTotalAccountsOpened(100L);
        response.setTotalAccountsApproved(80L);
        response.setTotalKycApproved(90L);
        response.setTotalKycRejected(10L);
        response.setTotalFraudDetected(5L);
        response.setConversionRate(80.0);
        return response;
    }

    // -------------------------------------------------------------------------
    // GET /daily/{date}
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /daily/{date} - found → 200 with AccountAnalyticsResponse")
    void getDailyAnalytics_found_returns200() throws Exception {
        // Arrange
        AccountAnalyticsResponse response = buildAnalyticsResponse();
        when(analyticsApplicationService.getDailyAnalytics(LocalDate.of(2024, 6, 15)))
                .thenReturn(response);

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/daily/2024-06-15"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.analyticsId").value("ANALYTICS-001"))
                .andExpect(jsonPath("$.totalAccountsOpened").value(100))
                .andExpect(jsonPath("$.conversionRate").value(80.0));
    }

    @Test
    @DisplayName("GET /daily/{date} - not found → 404 (NotFoundException via GlobalExceptionHandler)")
    void getDailyAnalytics_notFound_returns404() throws Exception {
        // Arrange
        when(analyticsApplicationService.getDailyAnalytics(any(LocalDate.class)))
                .thenThrow(new NotFoundException("No analytics found for date: 2024-06-15"));

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/daily/2024-06-15"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /daily/{date} - invalid date format → 500 (MethodArgumentTypeMismatchException falls to catch-all handler)")
    void getDailyAnalytics_invalidDateFormat_returns500() throws Exception {
        mockMvc.perform(get(BASE_URL + "/daily/not-a-date"))
                .andExpect(status().isInternalServerError());
    }

    // -------------------------------------------------------------------------
    // GET /range
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /range?from=...&to=... - valid range → 200 with list")
    void getAnalyticsRange_validRange_returns200() throws Exception {
        // Arrange
        AccountAnalyticsResponse response1 = buildAnalyticsResponse();
        AccountAnalyticsResponse response2 = buildAnalyticsResponse();
        response2.setDate(LocalDate.of(2024, 6, 16));

        when(analyticsApplicationService.getAnalyticsRange(
                LocalDate.of(2024, 6, 1), LocalDate.of(2024, 6, 30)))
                .thenReturn(List.of(response1, response2));

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/range")
                        .param("from", "2024-06-01")
                        .param("to", "2024-06-30"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("GET /range?from=...&to=... - empty result → 200 with empty array")
    void getAnalyticsRange_emptyResult_returns200EmptyArray() throws Exception {
        // Arrange
        when(analyticsApplicationService.getAnalyticsRange(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/range")
                        .param("from", "2024-01-01")
                        .param("to", "2024-01-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("GET /range - invalid range (from after to) → 400 (IllegalArgumentException)")
    void getAnalyticsRange_invalidRange_returns400() throws Exception {
        // Arrange
        when(analyticsApplicationService.getAnalyticsRange(any(LocalDate.class), any(LocalDate.class)))
                .thenThrow(new IllegalArgumentException("'from' date must not be after 'to' date"));

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/range")
                        .param("from", "2024-06-30")
                        .param("to", "2024-06-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /range - missing 'from' param → 500 (MissingServletRequestParameterException falls to catch-all handler)")
    void getAnalyticsRange_missingFromParam_returns500() throws Exception {
        mockMvc.perform(get(BASE_URL + "/range")
                        .param("to", "2024-06-30"))
                .andExpect(status().isInternalServerError());
    }

    @Test
    @DisplayName("GET /range - missing 'to' param → 500 (MissingServletRequestParameterException falls to catch-all handler)")
    void getAnalyticsRange_missingToParam_returns500() throws Exception {
        mockMvc.perform(get(BASE_URL + "/range")
                        .param("from", "2024-06-01"))
                .andExpect(status().isInternalServerError());
    }

    // -------------------------------------------------------------------------
    // GET /dashboard
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /dashboard → 200 with DashboardSummaryResponse")
    void getDashboardSummary_returns200() throws Exception {
        // Arrange
        DashboardSummaryResponse summary = DashboardSummaryResponse.builder()
                .totalAccountsOpened(300L)
                .totalAccountsApproved(240L)
                .totalAccountsRejected(10L)
                .totalKycApproved(270L)
                .totalKycRejected(30L)
                .totalFraudDetected(15L)
                .averageDepositAmount(BigDecimal.valueOf(500))
                .last7DaysTrend(List.of())
                .kycApprovalRate(90.0)
                .fraudRate(5.0)
                .generatedAt(LocalDateTime.now())
                .build();

        when(analyticsApplicationService.getDashboardSummary()).thenReturn(summary);

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.totalAccountsOpened").value(300))
                .andExpect(jsonPath("$.kycApprovalRate").value(90.0))
                .andExpect(jsonPath("$.fraudRate").value(5.0));
    }

    @Test
    @DisplayName("GET /dashboard - service throws → 500")
    void getDashboardSummary_serviceThrows_returns500() throws Exception {
        // Arrange
        when(analyticsApplicationService.getDashboardSummary())
                .thenThrow(new RuntimeException("Database error"));

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/dashboard"))
                .andExpect(status().is5xxServerError());
    }

    // -------------------------------------------------------------------------
    // GET /journey/{accountId}
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /journey/{accountId} - found → 200 with CustomerJourneyResponse")
    void getCustomerJourney_found_returns200() throws Exception {
        // Arrange
        CustomerJourneyResponse response = new CustomerJourneyResponse();
        response.setJourneyId("JOURNEY-001");
        response.setAccountId(ACCOUNT_ID);
        response.setTotalDurationMs(5000L);
        response.setAverageStepDurationMs(1250L);

        when(analyticsApplicationService.getCustomerJourney(ACCOUNT_ID)).thenReturn(response);

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/journey/" + ACCOUNT_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.journeyId").value("JOURNEY-001"))
                .andExpect(jsonPath("$.accountId").value(ACCOUNT_ID))
                .andExpect(jsonPath("$.totalDurationMs").value(5000))
                .andExpect(jsonPath("$.averageStepDurationMs").value(1250));
    }

    @Test
    @DisplayName("GET /journey/{accountId} - not found → 404")
    void getCustomerJourney_notFound_returns404() throws Exception {
        // Arrange
        when(analyticsApplicationService.getCustomerJourney(ACCOUNT_ID))
                .thenThrow(new NotFoundException("No customer journey found for accountId: " + ACCOUNT_ID));

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/journey/" + ACCOUNT_ID))
                .andExpect(status().isNotFound());
    }

    // -------------------------------------------------------------------------
    // Additional tests - date edge cases, field verification
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /daily/{date} - future date with no data → 404 (NotFoundException)")
    void getDailyAnalytics_futureDateNoData_returns404() throws Exception {
        // Arrange - service throws NotFoundException for a future date that has no data
        LocalDate futureDate = LocalDate.now().plusDays(30);
        when(analyticsApplicationService.getDailyAnalytics(any(LocalDate.class)))
                .thenThrow(new NotFoundException("No analytics found for date: " + futureDate));

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/daily/" + futureDate))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /dashboard → response content-type is application/json and contains expected fields")
    void getDashboardSummary_contentTypeAndExpectedFields() throws Exception {
        // Arrange
        DashboardSummaryResponse summary = DashboardSummaryResponse.builder()
                .totalAccountsOpened(500L)
                .totalAccountsApproved(400L)
                .totalAccountsRejected(50L)
                .totalKycApproved(450L)
                .totalKycRejected(30L)
                .totalFraudDetected(20L)
                .averageDepositAmount(BigDecimal.valueOf(1000))
                .last7DaysTrend(List.of())
                .kycApprovalRate(93.75)
                .fraudRate(4.0)
                .generatedAt(LocalDateTime.now())
                .build();

        when(analyticsApplicationService.getDashboardSummary()).thenReturn(summary);

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.kycApprovalRate").exists())
                .andExpect(jsonPath("$.fraudRate").exists())
                .andExpect(jsonPath("$.totalAccountsOpened").exists())
                .andExpect(jsonPath("$.kycApprovalRate").value(93.75))
                .andExpect(jsonPath("$.fraudRate").value(4.0))
                .andExpect(jsonPath("$.totalAccountsOpened").value(500));
    }

    @Test
    @DisplayName("GET /range valid → verify list size in response body equals size of service response")
    void getAnalyticsRange_validRange_verifyListSize() throws Exception {
        // Arrange - service returns 3 responses
        AccountAnalyticsResponse r1 = buildAnalyticsResponse();
        AccountAnalyticsResponse r2 = buildAnalyticsResponse();
        AccountAnalyticsResponse r3 = buildAnalyticsResponse();
        r2.setDate(LocalDate.of(2024, 6, 16));
        r3.setDate(LocalDate.of(2024, 6, 17));

        when(analyticsApplicationService.getAnalyticsRange(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(r1, r2, r3));

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/range")
                        .param("from", "2024-06-15")
                        .param("to", "2024-06-17"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    @DisplayName("GET /journey/{accountId} - found → verify averageStepDurationMs in response")
    void getCustomerJourney_found_verifyAverageStepDurationMs() throws Exception {
        // Arrange
        CustomerJourneyResponse response = new CustomerJourneyResponse();
        response.setJourneyId("JOURNEY-002");
        response.setAccountId(ACCOUNT_ID);
        response.setTotalDurationMs(10000L);
        response.setAverageStepDurationMs(2000L);

        when(analyticsApplicationService.getCustomerJourney(ACCOUNT_ID)).thenReturn(response);

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/journey/" + ACCOUNT_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.averageStepDurationMs").value(2000))
                .andExpect(jsonPath("$.totalDurationMs").value(10000));
    }
}
