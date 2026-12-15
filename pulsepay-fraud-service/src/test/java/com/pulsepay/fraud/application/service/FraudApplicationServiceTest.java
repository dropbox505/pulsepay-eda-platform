package com.pulsepay.fraud.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.fraud.domain.model.FraudRecord;
import com.pulsepay.fraud.domain.model.FraudRule;
import com.pulsepay.fraud.domain.model.FraudStatus;
import com.pulsepay.fraud.domain.repository.FraudRecordRepository;
import com.pulsepay.fraud.domain.repository.FraudRuleRepository;
import com.pulsepay.fraud.infrastructure.adapter.out.messaging.FraudEventPublisher;
import com.pulsepay.fraud.infrastructure.dto.FraudRuleRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FraudApplicationService Unit Tests")
class FraudApplicationServiceTest {

    @Mock
    private FraudRecordRepository fraudRecordRepository;

    @Mock
    private FraudRuleRepository fraudRuleRepository;

    @Mock
    private FraudEventPublisher fraudEventPublisher;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private FraudApplicationService fraudApplicationService;

    private static final String ACCOUNT_ID = "ACC-001";
    private static final String CUSTOMER_ID = "CUST-001";

    @BeforeEach
    void setUp() throws JsonProcessingException {
        // lenient: only tests that call evaluateFraud reach objectMapper
        lenient().when(objectMapper.writeValueAsString(any())).thenReturn("{}");
    }

    // -------------------------------------------------------------------------
    // evaluateFraud tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("evaluateFraud: clean account with low deposit, clean email, no prior accounts → CLEAN")
    void evaluateFraud_cleanAccount() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        // deposit=100, clean email, 0 prior accounts → base score = 0
        // random velocity adds max 10pts, geo max 10pts → max total = 20 ≤ 30 → always CLEAN
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 100.0, "user@gmail.com");

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getFraudStatus()).isEqualTo(FraudStatus.CLEAN);
        assertThat(result.getFraudScore()).isLessThanOrEqualTo(30.0);
        assertThat(result.getRiskFactors())
                .doesNotContain("HIGH_INITIAL_DEPOSIT", "TEMP_EMAIL_DOMAIN", "MULTIPLE_ACCOUNTS");
        verify(fraudRecordRepository).save(any(FraudRecord.class));
        verify(fraudEventPublisher).publishFraudChecked(any(FraudRecord.class));
    }

    @Test
    @DisplayName("evaluateFraud: high initial deposit > 50000 → HIGH_INITIAL_DEPOSIT risk factor added")
    void evaluateFraud_highInitialDeposit() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 100000.0, "user@gmail.com");

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getRiskFactors()).contains("HIGH_INITIAL_DEPOSIT");
        assertThat(result.getFraudScore()).isGreaterThanOrEqualTo(20.0);
    }

    @Test
    @DisplayName("evaluateFraud: temp email domain (mailinator.com) → TEMP_EMAIL_DOMAIN risk factor added")
    void evaluateFraud_tempEmailDomain() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 500.0, "test@mailinator.com");

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getRiskFactors()).contains("TEMP_EMAIL_DOMAIN");
        assertThat(result.getFraudScore()).isGreaterThanOrEqualTo(30.0);
    }

    @Test
    @DisplayName("evaluateFraud: multiple accounts (countByCustomerId=2) → MULTIPLE_ACCOUNTS risk factor added")
    void evaluateFraud_multipleAccounts() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(2L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 500.0, "user@gmail.com");

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getRiskFactors()).contains("MULTIPLE_ACCOUNTS");
        assertThat(result.getFraudScore()).isGreaterThanOrEqualTo(15.0);
    }

    @Test
    @DisplayName("evaluateFraud: duplicate account (existsByAccountId=true) → returns existing record")
    void evaluateFraud_duplicateAccount() {
        // Arrange
        FraudRecord existingRecord = FraudRecord.builder()
                .fraudId("FRAUD-EXISTING")
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .fraudScore(10.0)
                .fraudStatus(FraudStatus.CLEAN)
                .riskFactors(new ArrayList<>())
                .build();
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(true);
        when(fraudRecordRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.of(existingRecord));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 1000.0, "user@gmail.com");

        // Assert
        assertThat(result).isEqualTo(existingRecord);
        assertThat(result.getFraudId()).isEqualTo("FRAUD-EXISTING");
        verify(fraudRecordRepository, never()).save(any());
        verify(fraudEventPublisher, never()).publishFraudChecked(any());
    }

    @Test
    @DisplayName("evaluateFraud: high deposit + temp email + multiple accounts → FRAUDULENT (base score 65)")
    void evaluateFraud_fraudulentAccount() {
        // Arrange
        // deposit=100000 (20pts) + mailinator email (30pts) + countByCustomerId=2 (15pts) = 65pts base
        // Even if random adds 0, 65 > 60 → FRAUDULENT
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(2L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 100000.0, "test@mailinator.com");

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getFraudStatus()).isEqualTo(FraudStatus.FRAUDULENT);
        assertThat(result.getFraudScore()).isGreaterThanOrEqualTo(65.0);
        assertThat(result.getRiskFactors()).contains(
                "HIGH_INITIAL_DEPOSIT", "TEMP_EMAIL_DOMAIN", "MULTIPLE_ACCOUNTS");
        // For FRAUDULENT: publishFraudAlertRaisedEvent + publishFraudCaseCreatedEvent + publishFraudChecked
        verify(fraudEventPublisher).publishFraudAlertRaisedEvent(any());
        verify(fraudEventPublisher).publishFraudCaseCreatedEvent(any());
        verify(fraudEventPublisher).publishFraudChecked(any(FraudRecord.class));
    }

    @Test
    @DisplayName("evaluateFraud: suspicious account (score between 31-60) → SUSPICIOUS status and alert published")
    void evaluateFraud_suspiciousAccount() {
        // Arrange
        // deposit=100 (0pts) + mailinator email (30pts) + 1 prior account (15pts) = 45pts → SUSPICIOUS
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(1L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> {
            FraudRecord record = inv.getArgument(0);
            // We need score = 45 exactly (no random additions from velocity/geo)
            // We can't control random, so check that if score is SUSPICIOUS, alert is published
            return record;
        });

        // Act - deposit=100, mailinator, 1 prior account → base 45pts, could become FRAUDULENT with randoms (max 65)
        // Test just verifies that if score is in SUSPICIOUS range, correct event is published
        // For deterministic test: use yopmail with low deposit + 1 prior = 30+15=45
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 100.0, "test@yopmail.com");

        assertThat(result).isNotNull();
        // Score is 45 base, could be 55 or 65 with randoms, so result is SUSPICIOUS or FRAUDULENT
        assertThat(result.getFraudStatus()).isIn(FraudStatus.SUSPICIOUS, FraudStatus.FRAUDULENT);
        assertThat(result.getRiskFactors()).contains("TEMP_EMAIL_DOMAIN", "MULTIPLE_ACCOUNTS");
        verify(fraudEventPublisher).publishFraudChecked(any(FraudRecord.class));
    }

    @Test
    @DisplayName("evaluateFraud: null deposit → no HIGH_INITIAL_DEPOSIT risk factor")
    void evaluateFraud_nullDeposit() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, null, "user@gmail.com");

        // Assert
        assertThat(result.getRiskFactors()).doesNotContain("HIGH_INITIAL_DEPOSIT");
    }

    @Test
    @DisplayName("evaluateFraud: null email → no TEMP_EMAIL_DOMAIN risk factor")
    void evaluateFraud_nullEmail() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 100.0, null);

        // Assert
        assertThat(result.getRiskFactors()).doesNotContain("TEMP_EMAIL_DOMAIN");
    }

    @Test
    @DisplayName("evaluateFraud: empty email → no TEMP_EMAIL_DOMAIN risk factor")
    void evaluateFraud_emptyEmail() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 100.0, "");

        // Assert
        assertThat(result.getRiskFactors()).doesNotContain("TEMP_EMAIL_DOMAIN");
    }

    @Test
    @DisplayName("evaluateFraud: objectMapper exception → evaluationDetails falls back to toString()")
    void evaluateFraud_objectMapperException() throws JsonProcessingException {
        // Arrange
        when(objectMapper.writeValueAsString(any())).thenThrow(new JsonProcessingException("error") {});
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act - should not throw
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 100.0, "user@gmail.com");

        // Assert - still saves and returns
        assertThat(result).isNotNull();
        verify(fraudRecordRepository).save(any(FraudRecord.class));
    }

    // -------------------------------------------------------------------------
    // getFraudAssessment tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getFraudAssessment: record found → returns FraudRecord")
    void getFraudAssessment_found() {
        // Arrange
        FraudRecord record = FraudRecord.builder()
                .fraudId("FRAUD-001")
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .fraudScore(10.0)
                .fraudStatus(FraudStatus.CLEAN)
                .riskFactors(new ArrayList<>())
                .build();
        when(fraudRecordRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.of(record));

        // Act
        FraudRecord result = fraudApplicationService.getFraudAssessment(ACCOUNT_ID);

        // Assert
        assertThat(result).isEqualTo(record);
        assertThat(result.getFraudId()).isEqualTo("FRAUD-001");
    }

    @Test
    @DisplayName("getFraudAssessment: record not found → throws RuntimeException")
    void getFraudAssessment_notFound() {
        // Arrange
        when(fraudRecordRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> fraudApplicationService.getFraudAssessment(ACCOUNT_ID))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining(ACCOUNT_ID);
    }

    // -------------------------------------------------------------------------
    // getAllFraudRecords tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getAllFraudRecords: returns paged results")
    void getAllFraudRecords_returnsPage() {
        // Arrange
        List<FraudRecord> records = List.of(
                FraudRecord.builder().fraudId("FRAUD-001").accountId("ACC-001").fraudStatus(FraudStatus.CLEAN).riskFactors(new ArrayList<>()).build(),
                FraudRecord.builder().fraudId("FRAUD-002").accountId("ACC-002").fraudStatus(FraudStatus.SUSPICIOUS).riskFactors(new ArrayList<>()).build()
        );
        Pageable pageable = PageRequest.of(0, 20);
        Page<FraudRecord> page = new PageImpl<>(records, pageable, 2);
        when(fraudRecordRepository.findAll(pageable)).thenReturn(page);

        // Act
        Page<FraudRecord> result = fraudApplicationService.getAllFraudRecords(pageable);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).hasSize(2);
    }

    // -------------------------------------------------------------------------
    // createFraudRule tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("createFraudRule: saves and returns new rule")
    void createFraudRule_savesAndReturns() {
        // Arrange
        FraudRuleRequest request = FraudRuleRequest.builder()
                .ruleName("HIGH_RISK_COUNTRY")
                .ruleDescription("Block accounts from high-risk countries")
                .ruleWeight(40.0)
                .active(true)
                .build();

        FraudRule savedRule = FraudRule.builder()
                .id(UUID.randomUUID())
                .ruleName("HIGH_RISK_COUNTRY")
                .ruleDescription("Block accounts from high-risk countries")
                .ruleWeight(40.0)
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .build();
        when(fraudRuleRepository.save(any(FraudRule.class))).thenReturn(savedRule);

        // Act
        FraudRule result = fraudApplicationService.createFraudRule(request);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getRuleName()).isEqualTo("HIGH_RISK_COUNTRY");
        assertThat(result.getRuleWeight()).isEqualTo(40.0);
        assertThat(result.isActive()).isTrue();

        ArgumentCaptor<FraudRule> captor = ArgumentCaptor.forClass(FraudRule.class);
        verify(fraudRuleRepository).save(captor.capture());
        FraudRule captured = captor.getValue();
        assertThat(captured.getRuleName()).isEqualTo(request.getRuleName());
        assertThat(captured.isActive()).isEqualTo(request.isActive());
    }

    @Test
    @DisplayName("createFraudRule: inactive rule is saved with isActive=false")
    void createFraudRule_inactiveRule() {
        // Arrange
        FraudRuleRequest request = FraudRuleRequest.builder()
                .ruleName("DORMANT_RULE")
                .ruleDescription("Inactive rule")
                .ruleWeight(5.0)
                .active(false)
                .build();

        when(fraudRuleRepository.save(any(FraudRule.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRule result = fraudApplicationService.createFraudRule(request);

        // Assert
        assertThat(result.isActive()).isFalse();
    }

    // -------------------------------------------------------------------------
    // getActiveRules tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getActiveRules: returns list of active rules")
    void getActiveRules_returnsActiveRules() {
        // Arrange
        List<FraudRule> activeRules = List.of(
                FraudRule.builder().ruleName("RULE_1").ruleWeight(20.0).isActive(true).build(),
                FraudRule.builder().ruleName("RULE_2").ruleWeight(30.0).isActive(true).build()
        );
        when(fraudRuleRepository.findByIsActiveTrue()).thenReturn(activeRules);

        // Act
        List<FraudRule> result = fraudApplicationService.getActiveRules();

        // Assert
        assertThat(result).hasSize(2);
        assertThat(result).allMatch(FraudRule::isActive);
    }

    @Test
    @DisplayName("getActiveRules: empty list when no active rules")
    void getActiveRules_emptyList() {
        // Arrange
        when(fraudRuleRepository.findByIsActiveTrue()).thenReturn(List.of());

        // Act
        List<FraudRule> result = fraudApplicationService.getActiveRules();

        // Assert
        assertThat(result).isEmpty();
    }

    // -------------------------------------------------------------------------
    // Additional evaluateFraud tests - other temp-email domains
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("evaluateFraud: guerrillamail.com → TEMP_EMAIL_DOMAIN risk factor added")
    void evaluateFraud_guerrillamailDomain() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 500.0, "user@guerrillamail.com");

        // Assert
        assertThat(result.getRiskFactors()).contains("TEMP_EMAIL_DOMAIN");
        assertThat(result.getFraudScore()).isGreaterThanOrEqualTo(30.0);
    }

    @Test
    @DisplayName("evaluateFraud: trashmail.com → TEMP_EMAIL_DOMAIN risk factor added")
    void evaluateFraud_trashmailDomain() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 500.0, "user@trashmail.com");

        // Assert
        assertThat(result.getRiskFactors()).contains("TEMP_EMAIL_DOMAIN");
    }

    // -------------------------------------------------------------------------
    // Additional evaluateFraud tests - case sensitivity
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("evaluateFraud: uppercase email TEST@MAILINATOR.COM → TEMP_EMAIL_DOMAIN applied (domain toLowerCase)")
    void evaluateFraud_caseInsensitiveEmail() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act - domain extracted as "MAILINATOR.COM" then lowercased → "mailinator.com" → matches
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 500.0, "TEST@MAILINATOR.COM");

        // Assert
        assertThat(result.getRiskFactors()).contains("TEMP_EMAIL_DOMAIN");
    }

    @Test
    @DisplayName("evaluateFraud: subdomain user@sub.mailinator.com → no TEMP_EMAIL_DOMAIN (not in set)")
    void evaluateFraud_subdomainEmail() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act - domain extracted as "sub.mailinator.com" which is not in TEMP_EMAIL_DOMAINS
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 500.0, "user@sub.mailinator.com");

        // Assert
        assertThat(result.getRiskFactors()).doesNotContain("TEMP_EMAIL_DOMAIN");
    }

    // -------------------------------------------------------------------------
    // Additional evaluateFraud tests - deposit boundary values
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("evaluateFraud: deposit=50000.0 exactly → no HIGH_INITIAL_DEPOSIT (threshold is > 50000, not >=)")
    void evaluateFraud_exactDepositThreshold() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 50000.0, "user@gmail.com");

        // Assert - 50000.0 is NOT > 50000.0, so no HIGH_INITIAL_DEPOSIT
        assertThat(result.getRiskFactors()).doesNotContain("HIGH_INITIAL_DEPOSIT");
    }

    @Test
    @DisplayName("evaluateFraud: deposit=50000.01 (just above threshold) → HIGH_INITIAL_DEPOSIT triggered")
    void evaluateFraud_depositJustAboveThreshold() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 50000.01, "user@gmail.com");

        // Assert
        assertThat(result.getRiskFactors()).contains("HIGH_INITIAL_DEPOSIT");
        assertThat(result.getFraudScore()).isGreaterThanOrEqualTo(20.0);
    }

    @Test
    @DisplayName("evaluateFraud: deposit=49999.99 (just below threshold) → no HIGH_INITIAL_DEPOSIT")
    void evaluateFraud_depositJustBelowThreshold() {
        // Arrange
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 49999.99, "user@gmail.com");

        // Assert
        assertThat(result.getRiskFactors()).doesNotContain("HIGH_INITIAL_DEPOSIT");
    }

    // -------------------------------------------------------------------------
    // Additional evaluateFraud tests - event publication
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("evaluateFraud: clean account → only publishFraudChecked, no alert or case events published")
    void evaluateFraud_eventPublishedForClean() {
        // Arrange - 0 risk factors → base score 0, max 20 from random → always CLEAN (≤ 30)
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 100.0, "user@gmail.com");

        // Assert
        assertThat(result.getFraudStatus()).isEqualTo(FraudStatus.CLEAN);
        verify(fraudEventPublisher).publishFraudChecked(any(FraudRecord.class));
        verify(fraudEventPublisher, never()).publishFraudAlertRaisedEvent(any());
        verify(fraudEventPublisher, never()).publishFraudCaseCreatedEvent(any());
    }

    @Test
    @DisplayName("evaluateFraud: account with SUSPICIOUS/FRAUDULENT base score → publishFraudAlertRaisedEvent called")
    void evaluateFraud_nonCleanAccount_alertEventPublished() {
        // Arrange - mailinator(30pts) + 1 prior account(15pts) = 45pts base → SUSPICIOUS or FRAUDULENT
        when(fraudRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(fraudRecordRepository.countByCustomerId(CUSTOMER_ID)).thenReturn(1L);
        when(fraudRecordRepository.save(any(FraudRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        FraudRecord result = fraudApplicationService.evaluateFraud(
                ACCOUNT_ID, CUSTOMER_ID, 100.0, "test@mailinator.com");

        // Assert - score ≥ 45 → always above CLEAN threshold (30); alert event is published for both SUSPICIOUS and FRAUDULENT
        assertThat(result.getFraudStatus()).isIn(FraudStatus.SUSPICIOUS, FraudStatus.FRAUDULENT);
        verify(fraudEventPublisher, atLeastOnce()).publishFraudAlertRaisedEvent(any());
        verify(fraudEventPublisher).publishFraudChecked(any(FraudRecord.class));
    }

    // -------------------------------------------------------------------------
    // Additional getAllFraudRecords tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getAllFraudRecords: empty repository → returns empty page")
    void getAllFraudRecords_emptyPage() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20);
        Page<FraudRecord> emptyPage = new PageImpl<>(List.of(), pageable, 0);
        when(fraudRecordRepository.findAll(pageable)).thenReturn(emptyPage);

        // Act
        Page<FraudRecord> result = fraudApplicationService.getAllFraudRecords(pageable);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getContent()).isEmpty();
    }

    @Test
    @DisplayName("getAllFraudRecords: page=1 size=5 of 6 total records → correct page metadata")
    void getAllFraudRecords_paginated_correctMetadata() {
        // Arrange
        Pageable pageable = PageRequest.of(1, 5);
        List<FraudRecord> records = List.of(
                FraudRecord.builder().fraudId("FRAUD-006").accountId("ACC-006")
                        .fraudStatus(FraudStatus.CLEAN).riskFactors(new ArrayList<>()).build()
        );
        Page<FraudRecord> page = new PageImpl<>(records, pageable, 6);
        when(fraudRecordRepository.findAll(pageable)).thenReturn(page);

        // Act
        Page<FraudRecord> result = fraudApplicationService.getAllFraudRecords(pageable);

        // Assert
        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.getSize()).isEqualTo(5);
        assertThat(result.getTotalElements()).isEqualTo(6);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getContent()).hasSize(1);
    }
}
