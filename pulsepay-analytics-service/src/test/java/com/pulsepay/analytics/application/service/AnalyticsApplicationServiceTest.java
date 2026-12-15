package com.pulsepay.analytics.application.service;

import com.pulsepay.analytics.application.dto.AccountAnalyticsResponse;
import com.pulsepay.analytics.application.dto.CustomerJourneyResponse;
import com.pulsepay.analytics.application.dto.DashboardSummaryResponse;
import com.pulsepay.analytics.application.mapper.AnalyticsMapper;
import com.pulsepay.analytics.domain.model.AccountAnalytics;
import com.pulsepay.analytics.domain.model.CustomerJourney;
import com.pulsepay.analytics.domain.model.JourneyStatus;
import com.pulsepay.analytics.domain.repository.AccountAnalyticsRepository;
import com.pulsepay.analytics.domain.repository.CustomerJourneyRepository;
import com.pulsepay.analytics.infrastructure.adapter.in.rest.NotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AnalyticsApplicationService Unit Tests")
class AnalyticsApplicationServiceTest {

    @Mock
    private AccountAnalyticsRepository accountAnalyticsRepository;

    @Mock
    private CustomerJourneyRepository customerJourneyRepository;

    @Mock
    private AnalyticsMapper analyticsMapper;

    @InjectMocks
    private AnalyticsApplicationService analyticsApplicationService;

    private static final String ACCOUNT_ID = "ACC-001";
    private static final LocalDate TEST_DATE = LocalDate.of(2024, 6, 15);

    // -------------------------------------------------------------------------
    // Helper factories
    // -------------------------------------------------------------------------

    private AccountAnalytics buildAnalytics(LocalDate date, long opened, long approved, long kycApproved,
                                             long kycRejected, long fraudDetected, BigDecimal deposit) {
        return AccountAnalytics.builder()
                .id(UUID.randomUUID())
                .analyticsId("ANALYTICS-" + date)
                .date(date)
                .totalAccountsOpened(opened)
                .totalAccountsApproved(approved)
                .totalAccountsRejected(0L)
                .totalDepositAmount(deposit)
                .totalKycApproved(kycApproved)
                .totalKycRejected(kycRejected)
                .totalFraudDetected(fraudDetected)
                .build();
    }

    private AccountAnalyticsResponse buildAnalyticsResponse(Long opened, Long approved) {
        AccountAnalyticsResponse response = new AccountAnalyticsResponse();
        response.setTotalAccountsOpened(opened);
        response.setTotalAccountsApproved(approved);
        response.setTotalAccountsRejected(0L);
        response.setTotalKycApproved(0L);
        response.setTotalKycRejected(0L);
        response.setTotalFraudDetected(0L);
        return response;
    }

    // -------------------------------------------------------------------------
    // getDailyAnalytics tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getDailyAnalytics: analytics found → returns response with conversionRate calculated")
    void getDailyAnalytics_found_returnsEnrichedResponse() {
        // Arrange
        AccountAnalytics analytics = buildAnalytics(TEST_DATE, 100L, 80L, 90L, 10L, 5L, BigDecimal.valueOf(50000));
        AccountAnalyticsResponse rawResponse = buildAnalyticsResponse(100L, 80L);

        when(accountAnalyticsRepository.findByDate(TEST_DATE)).thenReturn(Optional.of(analytics));
        when(analyticsMapper.toAccountAnalyticsResponse(analytics)).thenReturn(rawResponse);

        // Act
        AccountAnalyticsResponse result = analyticsApplicationService.getDailyAnalytics(TEST_DATE);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getTotalAccountsOpened()).isEqualTo(100L);
        assertThat(result.getTotalAccountsApproved()).isEqualTo(80L);
        // conversionRate = 80/100 * 100 = 80.0
        assertThat(result.getConversionRate()).isEqualTo(80.0);
    }

    @Test
    @DisplayName("getDailyAnalytics: analytics with zero opened accounts → conversionRate is 0.0")
    void getDailyAnalytics_zeroOpenedAccounts_conversionRateIsZero() {
        // Arrange
        AccountAnalytics analytics = buildAnalytics(TEST_DATE, 0L, 0L, 0L, 0L, 0L, BigDecimal.ZERO);
        AccountAnalyticsResponse rawResponse = buildAnalyticsResponse(0L, 0L);

        when(accountAnalyticsRepository.findByDate(TEST_DATE)).thenReturn(Optional.of(analytics));
        when(analyticsMapper.toAccountAnalyticsResponse(analytics)).thenReturn(rawResponse);

        // Act
        AccountAnalyticsResponse result = analyticsApplicationService.getDailyAnalytics(TEST_DATE);

        // Assert
        assertThat(result.getConversionRate()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("getDailyAnalytics: not found → throws NotFoundException")
    void getDailyAnalytics_notFound_throwsNotFoundException() {
        // Arrange
        when(accountAnalyticsRepository.findByDate(TEST_DATE)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> analyticsApplicationService.getDailyAnalytics(TEST_DATE))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(TEST_DATE.toString());
    }

    @Test
    @DisplayName("getDailyAnalytics: null totalAccountsApproved → conversionRate is 0.0")
    void getDailyAnalytics_nullApproved_conversionRateIsZero() {
        // Arrange
        AccountAnalytics analytics = buildAnalytics(TEST_DATE, 10L, 5L, 0L, 0L, 0L, BigDecimal.ZERO);
        AccountAnalyticsResponse rawResponse = buildAnalyticsResponse(10L, null);

        when(accountAnalyticsRepository.findByDate(TEST_DATE)).thenReturn(Optional.of(analytics));
        when(analyticsMapper.toAccountAnalyticsResponse(analytics)).thenReturn(rawResponse);

        // Act
        AccountAnalyticsResponse result = analyticsApplicationService.getDailyAnalytics(TEST_DATE);

        // Assert - nullApproved means condition fails, conversionRate = 0.0
        assertThat(result.getConversionRate()).isEqualTo(0.0);
    }

    // -------------------------------------------------------------------------
    // getAnalyticsRange tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getAnalyticsRange: valid date range (from before to) → returns list")
    void getAnalyticsRange_validRange_returnsList() {
        // Arrange
        LocalDate from = LocalDate.of(2024, 6, 1);
        LocalDate to = LocalDate.of(2024, 6, 7);

        AccountAnalytics analytics1 = buildAnalytics(from, 10L, 8L, 9L, 1L, 0L, BigDecimal.valueOf(5000));
        AccountAnalytics analytics2 = buildAnalytics(to, 15L, 12L, 14L, 1L, 1L, BigDecimal.valueOf(7500));

        AccountAnalyticsResponse response1 = buildAnalyticsResponse(10L, 8L);
        AccountAnalyticsResponse response2 = buildAnalyticsResponse(15L, 12L);

        when(accountAnalyticsRepository.findByDateBetween(from, to)).thenReturn(List.of(analytics1, analytics2));
        when(analyticsMapper.toAccountAnalyticsResponse(analytics1)).thenReturn(response1);
        when(analyticsMapper.toAccountAnalyticsResponse(analytics2)).thenReturn(response2);

        // Act
        List<AccountAnalyticsResponse> result = analyticsApplicationService.getAnalyticsRange(from, to);

        // Assert
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getTotalAccountsOpened()).isEqualTo(10L);
        assertThat(result.get(1).getTotalAccountsOpened()).isEqualTo(15L);
        // Conversion rates are calculated
        assertThat(result.get(0).getConversionRate()).isEqualTo(80.0);
        assertThat(result.get(1).getConversionRate()).isEqualTo(80.0);
    }

    @Test
    @DisplayName("getAnalyticsRange: same day range (from == to) → valid, returns single entry")
    void getAnalyticsRange_sameDayRange_returnsSingleEntry() {
        // Arrange
        AccountAnalytics analytics = buildAnalytics(TEST_DATE, 5L, 5L, 5L, 0L, 0L, BigDecimal.valueOf(2500));
        AccountAnalyticsResponse response = buildAnalyticsResponse(5L, 5L);

        when(accountAnalyticsRepository.findByDateBetween(TEST_DATE, TEST_DATE)).thenReturn(List.of(analytics));
        when(analyticsMapper.toAccountAnalyticsResponse(analytics)).thenReturn(response);

        // Act
        List<AccountAnalyticsResponse> result = analyticsApplicationService.getAnalyticsRange(TEST_DATE, TEST_DATE);

        // Assert
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("getAnalyticsRange: from after to → throws IllegalArgumentException")
    void getAnalyticsRange_invalidRange_throwsIllegalArgumentException() {
        // Arrange
        LocalDate from = LocalDate.of(2024, 6, 10);
        LocalDate to = LocalDate.of(2024, 6, 1);

        // Act & Assert
        assertThatThrownBy(() -> analyticsApplicationService.getAnalyticsRange(from, to))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("from");
    }

    @Test
    @DisplayName("getAnalyticsRange: empty result when no data in range → returns empty list")
    void getAnalyticsRange_noData_returnsEmptyList() {
        // Arrange
        LocalDate from = LocalDate.of(2024, 1, 1);
        LocalDate to = LocalDate.of(2024, 1, 7);
        when(accountAnalyticsRepository.findByDateBetween(from, to)).thenReturn(List.of());

        // Act
        List<AccountAnalyticsResponse> result = analyticsApplicationService.getAnalyticsRange(from, to);

        // Assert
        assertThat(result).isEmpty();
    }

    // -------------------------------------------------------------------------
    // getDashboardSummary tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getDashboardSummary: calculates totals, kycApprovalRate, and fraudRate correctly")
    void getDashboardSummary_calculatesCorrectly() {
        // Arrange
        AccountAnalytics day1 = buildAnalytics(TEST_DATE.minusDays(1), 100L, 80L, 90L, 10L, 5L, BigDecimal.valueOf(50000));
        AccountAnalytics day2 = buildAnalytics(TEST_DATE, 200L, 160L, 180L, 20L, 10L, BigDecimal.valueOf(100000));
        List<AccountAnalytics> allAnalytics = List.of(day1, day2);

        // For last 7 days trend
        AccountAnalyticsResponse resp1 = buildAnalyticsResponse(100L, 80L);
        AccountAnalyticsResponse resp2 = buildAnalyticsResponse(200L, 160L);

        when(accountAnalyticsRepository.findAll()).thenReturn(allAnalytics);
        when(accountAnalyticsRepository.findByDateBetween(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(day1, day2));
        when(analyticsMapper.toAccountAnalyticsResponse(day1)).thenReturn(resp1);
        when(analyticsMapper.toAccountAnalyticsResponse(day2)).thenReturn(resp2);

        // Act
        DashboardSummaryResponse result = analyticsApplicationService.getDashboardSummary();

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getTotalAccountsOpened()).isEqualTo(300L);  // 100+200
        assertThat(result.getTotalAccountsApproved()).isEqualTo(240L); // 80+160
        assertThat(result.getTotalKycApproved()).isEqualTo(270L);      // 90+180
        assertThat(result.getTotalKycRejected()).isEqualTo(30L);       // 10+20
        assertThat(result.getTotalFraudDetected()).isEqualTo(15L);     // 5+10

        // kycApprovalRate = 270 / (270+30) * 100 = 90.0%
        assertThat(result.getKycApprovalRate()).isEqualTo(90.0);

        // fraudRate = 15 / 300 * 100 = 5.0%
        assertThat(result.getFraudRate()).isEqualTo(5.0);

        // averageDepositAmount = (50000+100000)/300
        assertThat(result.getAverageDepositAmount()).isNotNull();

        // last7DaysTrend populated
        assertThat(result.getLast7DaysTrend()).hasSize(2);
        assertThat(result.getGeneratedAt()).isNotNull();
    }

    @Test
    @DisplayName("getDashboardSummary: empty data → all zeros and zero rates")
    void getDashboardSummary_emptyData_returnsZeros() {
        // Arrange
        when(accountAnalyticsRepository.findAll()).thenReturn(List.of());
        when(accountAnalyticsRepository.findByDateBetween(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());

        // Act
        DashboardSummaryResponse result = analyticsApplicationService.getDashboardSummary();

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getTotalAccountsOpened()).isZero();
        assertThat(result.getTotalAccountsApproved()).isZero();
        assertThat(result.getTotalKycApproved()).isZero();
        assertThat(result.getTotalFraudDetected()).isZero();
        assertThat(result.getKycApprovalRate()).isEqualTo(0.0);
        assertThat(result.getFraudRate()).isEqualTo(0.0);
        assertThat(result.getAverageDepositAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getLast7DaysTrend()).isEmpty();
    }

    @Test
    @DisplayName("getDashboardSummary: zero KYC processed → kycApprovalRate is 0.0")
    void getDashboardSummary_zeroKycProcessed_rateIsZero() {
        // Arrange - analytics with KYC counts all zero
        AccountAnalytics analytics = buildAnalytics(TEST_DATE, 50L, 40L, 0L, 0L, 2L, BigDecimal.valueOf(25000));
        when(accountAnalyticsRepository.findAll()).thenReturn(List.of(analytics));
        when(accountAnalyticsRepository.findByDateBetween(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());

        // Act
        DashboardSummaryResponse result = analyticsApplicationService.getDashboardSummary();

        // Assert
        assertThat(result.getKycApprovalRate()).isEqualTo(0.0);
    }

    // -------------------------------------------------------------------------
    // getCustomerJourney tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getCustomerJourney: found → returns enriched journey with averageStepDurationMs")
    void getCustomerJourney_found_returnsEnrichedResponse() {
        // Arrange
        CustomerJourney journey = CustomerJourney.builder()
                .id(UUID.randomUUID())
                .journeyId("JOURNEY-001")
                .accountId(ACCOUNT_ID)
                .customerId("CUST-001")
                .totalDurationMs(5000L)
                .finalStatus(JourneyStatus.COMPLETED)
                .journeyStarted(LocalDateTime.now().minusSeconds(5))
                .accountCreated(LocalDateTime.now().minusSeconds(4))
                .kycCompleted(LocalDateTime.now().minusSeconds(3))
                .fraudChecked(LocalDateTime.now().minusSeconds(2))
                .journeyCompleted(LocalDateTime.now())
                .build();

        CustomerJourneyResponse rawResponse = new CustomerJourneyResponse();
        rawResponse.setJourneyId("JOURNEY-001");
        rawResponse.setAccountId(ACCOUNT_ID);
        rawResponse.setTotalDurationMs(5000L);
        rawResponse.setAccountCreated(LocalDateTime.now().minusSeconds(4));
        rawResponse.setKycCompleted(LocalDateTime.now().minusSeconds(3));
        rawResponse.setFraudChecked(LocalDateTime.now().minusSeconds(2));
        rawResponse.setJourneyCompleted(LocalDateTime.now());
        // notificationSent and kycInitiated are null

        when(customerJourneyRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.of(journey));
        when(analyticsMapper.toCustomerJourneyResponse(journey)).thenReturn(rawResponse);

        // Act
        CustomerJourneyResponse result = analyticsApplicationService.getCustomerJourney(ACCOUNT_ID);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getJourneyId()).isEqualTo("JOURNEY-001");
        assertThat(result.getAverageStepDurationMs()).isNotNull();
        // 4 non-null steps (accountCreated, kycCompleted, fraudChecked, journeyCompleted)
        // averageStepDurationMs = 5000 / 4 = 1250
        assertThat(result.getAverageStepDurationMs()).isEqualTo(1250L);
    }

    @Test
    @DisplayName("getCustomerJourney: totalDurationMs = 0 → averageStepDurationMs is 0")
    void getCustomerJourney_zeroDuration_averageIsZero() {
        // Arrange
        CustomerJourney journey = CustomerJourney.builder()
                .id(UUID.randomUUID())
                .journeyId("JOURNEY-001")
                .accountId(ACCOUNT_ID)
                .totalDurationMs(0L)
                .build();

        CustomerJourneyResponse rawResponse = new CustomerJourneyResponse();
        rawResponse.setJourneyId("JOURNEY-001");
        rawResponse.setAccountId(ACCOUNT_ID);
        rawResponse.setTotalDurationMs(0L);

        when(customerJourneyRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.of(journey));
        when(analyticsMapper.toCustomerJourneyResponse(journey)).thenReturn(rawResponse);

        // Act
        CustomerJourneyResponse result = analyticsApplicationService.getCustomerJourney(ACCOUNT_ID);

        // Assert
        assertThat(result.getAverageStepDurationMs()).isEqualTo(0L);
    }

    @Test
    @DisplayName("getCustomerJourney: null totalDurationMs → averageStepDurationMs is 0")
    void getCustomerJourney_nullDuration_averageIsZero() {
        // Arrange
        CustomerJourney journey = CustomerJourney.builder()
                .id(UUID.randomUUID())
                .journeyId("JOURNEY-001")
                .accountId(ACCOUNT_ID)
                .build();

        CustomerJourneyResponse rawResponse = new CustomerJourneyResponse();
        rawResponse.setJourneyId("JOURNEY-001");
        rawResponse.setTotalDurationMs(null);

        when(customerJourneyRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.of(journey));
        when(analyticsMapper.toCustomerJourneyResponse(journey)).thenReturn(rawResponse);

        // Act
        CustomerJourneyResponse result = analyticsApplicationService.getCustomerJourney(ACCOUNT_ID);

        // Assert
        assertThat(result.getAverageStepDurationMs()).isEqualTo(0L);
    }

    @Test
    @DisplayName("getCustomerJourney: not found → throws NotFoundException")
    void getCustomerJourney_notFound_throwsNotFoundException() {
        // Arrange
        when(customerJourneyRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> analyticsApplicationService.getCustomerJourney(ACCOUNT_ID))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ACCOUNT_ID);
    }

    @Test
    @DisplayName("getCustomerJourney: all steps completed → averageStepDurationMs = totalDurationMs / 5")
    void getCustomerJourney_allStepsCompleted_calculatesCorrectAverage() {
        // Arrange
        LocalDateTime now = LocalDateTime.now();
        CustomerJourney journey = CustomerJourney.builder()
                .journeyId("JOURNEY-ALL")
                .accountId(ACCOUNT_ID)
                .totalDurationMs(10000L)
                .accountCreated(now)
                .kycCompleted(now)
                .fraudChecked(now)
                .notificationSent(now)
                .journeyCompleted(now)
                .build();

        CustomerJourneyResponse rawResponse = new CustomerJourneyResponse();
        rawResponse.setTotalDurationMs(10000L);
        rawResponse.setAccountCreated(now);
        rawResponse.setKycCompleted(now);
        rawResponse.setFraudChecked(now);
        rawResponse.setNotificationSent(now);
        rawResponse.setJourneyCompleted(now);

        when(customerJourneyRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.of(journey));
        when(analyticsMapper.toCustomerJourneyResponse(journey)).thenReturn(rawResponse);

        // Act
        CustomerJourneyResponse result = analyticsApplicationService.getCustomerJourney(ACCOUNT_ID);

        // Assert: 5 steps, 10000ms total → avg = 2000ms
        assertThat(result.getAverageStepDurationMs()).isEqualTo(2000L);
    }

    // -------------------------------------------------------------------------
    // Additional getDailyAnalytics tests - conversion rate edge cases
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getDailyAnalytics: zero approved accounts (opened=100, approved=0) → conversionRate=0.0")
    void getDailyAnalytics_zeroApproved_conversionRateIsZero() {
        // Arrange
        AccountAnalytics analytics = buildAnalytics(TEST_DATE, 100L, 0L, 0L, 0L, 0L, BigDecimal.ZERO);
        AccountAnalyticsResponse rawResponse = buildAnalyticsResponse(100L, 0L);

        when(accountAnalyticsRepository.findByDate(TEST_DATE)).thenReturn(Optional.of(analytics));
        when(analyticsMapper.toAccountAnalyticsResponse(analytics)).thenReturn(rawResponse);

        // Act
        AccountAnalyticsResponse result = analyticsApplicationService.getDailyAnalytics(TEST_DATE);

        // Assert - 0 approved out of 100 opened → conversionRate = 0 / 100 * 100 = 0.0
        assertThat(result.getConversionRate()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("getDailyAnalytics: all accounts approved (opened=100, approved=100) → conversionRate=100.0")
    void getDailyAnalytics_allApproved_conversionRateIsHundred() {
        // Arrange
        AccountAnalytics analytics = buildAnalytics(TEST_DATE, 100L, 100L, 100L, 0L, 0L, BigDecimal.valueOf(50000));
        AccountAnalyticsResponse rawResponse = buildAnalyticsResponse(100L, 100L);

        when(accountAnalyticsRepository.findByDate(TEST_DATE)).thenReturn(Optional.of(analytics));
        when(analyticsMapper.toAccountAnalyticsResponse(analytics)).thenReturn(rawResponse);

        // Act
        AccountAnalyticsResponse result = analyticsApplicationService.getDailyAnalytics(TEST_DATE);

        // Assert - 100 approved out of 100 opened → conversionRate = 100.0
        assertThat(result.getConversionRate()).isEqualTo(100.0);
    }

    // -------------------------------------------------------------------------
    // Additional getAnalyticsRange tests - edge cases
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getAnalyticsRange: very long range (2020-01-01 to today) → no exception, returns all data")
    void getAnalyticsRange_veryLongRange_returnsData() {
        // Arrange
        LocalDate from = LocalDate.of(2020, 1, 1);
        LocalDate to = LocalDate.now();

        AccountAnalytics analytics = buildAnalytics(from, 10L, 8L, 9L, 1L, 0L, BigDecimal.valueOf(5000));
        AccountAnalyticsResponse response = buildAnalyticsResponse(10L, 8L);

        when(accountAnalyticsRepository.findByDateBetween(from, to)).thenReturn(List.of(analytics));
        when(analyticsMapper.toAccountAnalyticsResponse(analytics)).thenReturn(response);

        // Act
        List<AccountAnalyticsResponse> result = analyticsApplicationService.getAnalyticsRange(from, to);

        // Assert - no exception thrown, data returned
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTotalAccountsOpened()).isEqualTo(10L);
    }

    @Test
    @DisplayName("getAnalyticsRange: null 'from' parameter → throws NullPointerException")
    void getAnalyticsRange_nullFrom_throwsNullPointerException() {
        // Act & Assert - from.isAfter(to) throws NPE when from is null
        assertThatThrownBy(() -> analyticsApplicationService.getAnalyticsRange(null, TEST_DATE))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("getAnalyticsRange: null 'to' parameter → throws NullPointerException")
    void getAnalyticsRange_nullTo_throwsNullPointerException() {
        // Act & Assert - from.isAfter(null) throws NPE when to is null
        assertThatThrownBy(() -> analyticsApplicationService.getAnalyticsRange(TEST_DATE, null))
                .isInstanceOf(NullPointerException.class);
    }

    // -------------------------------------------------------------------------
    // Additional getDashboardSummary tests - fraud rate and single record
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getDashboardSummary: single record → correct totals, kycApprovalRate, and fraudRate")
    void getDashboardSummary_singleRecord_correctCalculations() {
        // Arrange
        // opened=50, approved=40, kycApproved=45, kycRejected=5, fraudDetected=2
        AccountAnalytics analytics = buildAnalytics(TEST_DATE, 50L, 40L, 45L, 5L, 2L, BigDecimal.valueOf(25000));

        when(accountAnalyticsRepository.findAll()).thenReturn(List.of(analytics));
        when(accountAnalyticsRepository.findByDateBetween(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());

        // Act
        DashboardSummaryResponse result = analyticsApplicationService.getDashboardSummary();

        // Assert
        assertThat(result.getTotalAccountsOpened()).isEqualTo(50L);
        assertThat(result.getTotalAccountsApproved()).isEqualTo(40L);
        assertThat(result.getTotalKycApproved()).isEqualTo(45L);
        assertThat(result.getTotalFraudDetected()).isEqualTo(2L);
        // kycApprovalRate = 45 / (45+5) * 100 = 90.0
        assertThat(result.getKycApprovalRate()).isEqualTo(90.0);
        // fraudRate = 2 / 50 * 100 = 4.0
        assertThat(result.getFraudRate()).isEqualTo(4.0);
    }

    @Test
    @DisplayName("getDashboardSummary: all accounts detected as fraud → fraudRate=100.0")
    void getDashboardSummary_allFraudulent_fraudRateHundred() {
        // Arrange - 100 accounts opened, 100 fraud detected
        AccountAnalytics analytics = buildAnalytics(TEST_DATE, 100L, 0L, 0L, 0L, 100L, BigDecimal.ZERO);

        when(accountAnalyticsRepository.findAll()).thenReturn(List.of(analytics));
        when(accountAnalyticsRepository.findByDateBetween(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());

        // Act
        DashboardSummaryResponse result = analyticsApplicationService.getDashboardSummary();

        // Assert - fraudRate = 100 / 100 * 100 = 100.0
        assertThat(result.getFraudRate()).isEqualTo(100.0);
        assertThat(result.getTotalFraudDetected()).isEqualTo(100L);
    }

    @Test
    @DisplayName("getDashboardSummary: zero fraud detected → fraudRate=0.0")
    void getDashboardSummary_zeroFraud_fraudRateZero() {
        // Arrange - 200 accounts opened, 0 fraud detected
        AccountAnalytics analytics = buildAnalytics(TEST_DATE, 200L, 180L, 190L, 10L, 0L, BigDecimal.valueOf(100000));

        when(accountAnalyticsRepository.findAll()).thenReturn(List.of(analytics));
        when(accountAnalyticsRepository.findByDateBetween(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());

        // Act
        DashboardSummaryResponse result = analyticsApplicationService.getDashboardSummary();

        // Assert
        assertThat(result.getFraudRate()).isEqualTo(0.0);
        assertThat(result.getTotalFraudDetected()).isEqualTo(0L);
    }

    // -------------------------------------------------------------------------
    // Additional getCustomerJourney tests - partial steps
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getCustomerJourney: only 2 steps completed → averageStepDurationMs = totalDurationMs / 2")
    void getCustomerJourney_partialSteps_twoCompleted() {
        // Arrange - only accountCreated and kycCompleted are non-null (2 steps)
        LocalDateTime now = LocalDateTime.now();
        CustomerJourney journey = CustomerJourney.builder()
                .id(UUID.randomUUID())
                .journeyId("JOURNEY-PARTIAL")
                .accountId(ACCOUNT_ID)
                .totalDurationMs(6000L)
                .build();

        CustomerJourneyResponse rawResponse = new CustomerJourneyResponse();
        rawResponse.setJourneyId("JOURNEY-PARTIAL");
        rawResponse.setAccountId(ACCOUNT_ID);
        rawResponse.setTotalDurationMs(6000L);
        rawResponse.setAccountCreated(now);    // step 1 completed
        rawResponse.setKycCompleted(now);      // step 2 completed
        rawResponse.setFraudChecked(null);     // not completed
        rawResponse.setNotificationSent(null); // not completed
        rawResponse.setJourneyCompleted(null); // not completed

        when(customerJourneyRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.of(journey));
        when(analyticsMapper.toCustomerJourneyResponse(journey)).thenReturn(rawResponse);

        // Act
        CustomerJourneyResponse result = analyticsApplicationService.getCustomerJourney(ACCOUNT_ID);

        // Assert - 2 non-null steps, 6000ms total → 6000 / 2 = 3000ms avg
        assertThat(result.getAverageStepDurationMs()).isEqualTo(3000L);
    }
}
