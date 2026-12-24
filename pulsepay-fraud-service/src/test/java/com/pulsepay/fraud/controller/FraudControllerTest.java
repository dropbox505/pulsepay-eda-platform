package com.pulsepay.fraud.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.fraud.controller.FraudController;
import com.pulsepay.fraud.dto.FraudAssessmentResponse;
import com.pulsepay.fraud.dto.FraudRecordDto;
import com.pulsepay.fraud.dto.FraudRuleDto;
import com.pulsepay.fraud.dto.FraudRuleRequest;
import com.pulsepay.fraud.entity.FraudRecord;
import com.pulsepay.fraud.entity.FraudRule;
import com.pulsepay.fraud.entity.FraudStatus;
import com.pulsepay.fraud.mapper.FraudMapper;
import com.pulsepay.fraud.service.FraudApplicationService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * FraudController Web Layer Tests.
 *
 * Uses httpBasic() post-processor with the in-memory users from SecurityConfig so that
 * BasicAuthenticationFilter (which runs AFTER SecurityContextHolderFilter) correctly
 * sets the security context even with SessionCreationPolicy.STATELESS.
 *
 * In-memory users (from SecurityConfig):
 *   admin         / admin123     → ROLE_ADMIN, ROLE_FRAUD_ANALYST
 *   fraud_analyst / analyst123  → ROLE_FRAUD_ANALYST
 *   api_user      / api123      → ROLE_USER
 */
@WebMvcTest(FraudController.class)
@Import({com.pulsepay.fraud.config.SecurityConfig.class,
        FraudControllerTest.JacksonTestConfiguration.class})
@DisplayName("FraudController Web Layer Tests")
class FraudControllerTest {

    @TestConfiguration
    static class JacksonTestConfiguration {
        @Bean
        ObjectMapper objectMapper() {
            ObjectMapper mapper = new ObjectMapper();
            mapper.registerModule(new JavaTimeModule());
            mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
            return mapper;
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private FraudApplicationService fraudApplicationService;

    @MockitoBean
    private FraudMapper fraudMapper;

    private static final String BASE_URL = "/api/v1/fraud";
    private static final String ACCOUNT_ID = "ACC-001";

    // -------------------------------------------------------------------------
    // GET /assessment/{accountId}
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /assessment/{accountId} - found → 200 with response body")
    void getFraudAssessment_found_returns200() throws Exception {
        FraudRecord record = FraudRecord.builder()
                .fraudId("FRAUD-001")
                .accountId(ACCOUNT_ID)
                .customerId("CUST-001")
                .fraudScore(10.0)
                .fraudStatus(FraudStatus.CLEAN)
                .riskFactors(new ArrayList<>())
                .createdAt(LocalDateTime.now())
                .build();

        FraudAssessmentResponse response = FraudAssessmentResponse.builder()
                .fraudId("FRAUD-001")
                .accountId(ACCOUNT_ID)
                .customerId("CUST-001")
                .fraudScore(10.0)
                .fraudStatus(FraudStatus.CLEAN)
                .riskFactors(new ArrayList<>())
                .build();

        when(fraudApplicationService.getFraudAssessment(ACCOUNT_ID)).thenReturn(record);
        when(fraudMapper.toAssessmentResponse(record)).thenReturn(response);

        mockMvc.perform(get(BASE_URL + "/assessment/" + ACCOUNT_ID)
                        .with(httpBasic("api_user", "api123")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.fraudId").value("FRAUD-001"))
                .andExpect(jsonPath("$.accountId").value(ACCOUNT_ID))
                .andExpect(jsonPath("$.fraudStatus").value("CLEAN"));
    }

    @Test
    @DisplayName("GET /assessment/{accountId} - not found → 404 (RuntimeException mapped by GlobalExceptionHandler)")
    void getFraudAssessment_notFound_returns404() throws Exception {
        when(fraudApplicationService.getFraudAssessment(ACCOUNT_ID))
                .thenThrow(new RuntimeException("Fraud record not found for accountId: " + ACCOUNT_ID));

        mockMvc.perform(get(BASE_URL + "/assessment/" + ACCOUNT_ID)
                        .with(httpBasic("api_user", "api123")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /assessment/{accountId} - unauthenticated → 401")
    void getFraudAssessment_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get(BASE_URL + "/assessment/" + ACCOUNT_ID))
                .andExpect(status().isUnauthorized());
    }

    // -------------------------------------------------------------------------
    // GET /records
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /records with ADMIN role → 200 with paged response")
    void getAllFraudRecords_adminRole_returns200() throws Exception {
        FraudRecord record = FraudRecord.builder()
                .fraudId("FRAUD-001")
                .accountId(ACCOUNT_ID)
                .fraudStatus(FraudStatus.CLEAN)
                .fraudScore(5.0)
                .riskFactors(new ArrayList<>())
                .build();
        FraudRecordDto dto = FraudRecordDto.builder()
                .fraudId("FRAUD-001")
                .accountId(ACCOUNT_ID)
                .fraudStatus(FraudStatus.CLEAN)
                .fraudScore(5.0)
                .build();

        Page<FraudRecord> page = new PageImpl<>(List.of(record), PageRequest.of(0, 20), 1);
        when(fraudApplicationService.getAllFraudRecords(any())).thenReturn(page);
        when(fraudMapper.toDto(record)).thenReturn(dto);

        mockMvc.perform(get(BASE_URL + "/records")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].fraudId").value("FRAUD-001"));
    }

    @Test
    @DisplayName("GET /records with FRAUD_ANALYST role → 200")
    void getAllFraudRecords_fraudAnalystRole_returns200() throws Exception {
        Page<FraudRecord> emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0);
        when(fraudApplicationService.getAllFraudRecords(any())).thenReturn(emptyPage);

        mockMvc.perform(get(BASE_URL + "/records")
                        .with(httpBasic("fraud_analyst", "analyst123")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /records with USER role → 403 (insufficient role for @PreAuthorize)")
    void getAllFraudRecords_userRole_returns403() throws Exception {
        mockMvc.perform(get(BASE_URL + "/records")
                        .with(httpBasic("api_user", "api123")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /records - unauthenticated → 401")
    void getAllFraudRecords_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get(BASE_URL + "/records"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /records with explicit pagination params (page=0, size=5) → 200")
    void getAllFraudRecords_withPaginationParams_returns200() throws Exception {
        Page<FraudRecord> emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 5), 0);
        when(fraudApplicationService.getAllFraudRecords(any())).thenReturn(emptyPage);

        mockMvc.perform(get(BASE_URL + "/records")
                        .param("page", "0")
                        .param("size", "5")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON));
    }

    // -------------------------------------------------------------------------
    // POST /rules
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("POST /rules with ADMIN role and valid body → 201")
    void createFraudRule_adminRole_returns201() throws Exception {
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

        FraudRuleDto ruleDto = FraudRuleDto.builder()
                .ruleName("HIGH_RISK_COUNTRY")
                .ruleDescription("Block accounts from high-risk countries")
                .ruleWeight(40.0)
                .build();

        when(fraudApplicationService.createFraudRule(any(FraudRuleRequest.class))).thenReturn(savedRule);
        when(fraudMapper.toRuleDto(savedRule)).thenReturn(ruleDto);

        mockMvc.perform(post(BASE_URL + "/rules")
                        .with(httpBasic("admin", "admin123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ruleName").value("HIGH_RISK_COUNTRY"));
    }

    @Test
    @DisplayName("POST /rules with FRAUD_ANALYST role → 403 (requires ADMIN role)")
    void createFraudRule_fraudAnalystRole_returns403() throws Exception {
        FraudRuleRequest request = FraudRuleRequest.builder()
                .ruleName("TEST_RULE")
                .ruleDescription("Description")
                .ruleWeight(10.0)
                .active(true)
                .build();

        mockMvc.perform(post(BASE_URL + "/rules")
                        .with(httpBasic("fraud_analyst", "analyst123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /rules with invalid body (missing ruleName) → 400")
    void createFraudRule_invalidBody_returns400() throws Exception {
        FraudRuleRequest invalidRequest = FraudRuleRequest.builder()
                .ruleDescription("Description")
                .ruleWeight(10.0)
                .build();

        mockMvc.perform(post(BASE_URL + "/rules")
                        .with(httpBasic("admin", "admin123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /rules - unauthenticated → 401")
    void createFraudRule_unauthenticated_returns401() throws Exception {
        FraudRuleRequest request = FraudRuleRequest.builder()
                .ruleName("TEST_RULE")
                .ruleDescription("Description")
                .ruleWeight(10.0)
                .active(true)
                .build();

        mockMvc.perform(post(BASE_URL + "/rules")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /assessment/{accountId} - service throws IllegalStateException → 400 (handled by GlobalExceptionHandler)")
    void getFraudAssessment_serviceThrowsIllegalState_returns400() throws Exception {
        when(fraudApplicationService.getFraudAssessment(ACCOUNT_ID))
                .thenThrow(new IllegalStateException("Unexpected state"));

        mockMvc.perform(get(BASE_URL + "/assessment/" + ACCOUNT_ID)
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isBadRequest());
    }
}
