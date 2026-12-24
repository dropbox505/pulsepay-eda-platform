package com.pulsepay.kyc.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.kyc.controller.KycController;
import com.pulsepay.kyc.dto.KycRecordDto;
import com.pulsepay.kyc.dto.KycStatusResponse;
import com.pulsepay.kyc.dto.ManualReviewRequest;
import com.pulsepay.kyc.entity.KycRecord;
import com.pulsepay.kyc.entity.KycStatus;
import com.pulsepay.kyc.mapper.KycMapper;
import com.pulsepay.kyc.service.KycApplicationService;

/**
 * KycController Web Layer Tests.
 *
 * Uses httpBasic() post-processor with the in-memory users from SecurityConfig so that
 * BasicAuthenticationFilter (which runs AFTER SecurityContextHolderFilter) correctly
 * sets the security context even with SessionCreationPolicy.STATELESS.
 *
 * In-memory users (from SecurityConfig):
 *   admin       / admin123    → ROLE_ADMIN, ROLE_KYC_OFFICER
 *   kyc_officer / officer123 → ROLE_KYC_OFFICER
 *   api_user    / api123     → ROLE_USER
 */
@WebMvcTest(KycController.class)
@Import({com.pulsepay.kyc.config.SecurityConfig.class,
        KycControllerTest.JacksonTestConfiguration.class})
@DisplayName("KycController Web Layer Tests")
class KycControllerTest {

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
    private KycApplicationService kycApplicationService;

    @MockitoBean
    private KycMapper kycMapper;

    private static final String BASE_URL = "/api/v1/kyc";
    private static final String ACCOUNT_ID = "ACC-001";
    private static final String KYC_ID = "KYC-TESTID1";

    // -------------------------------------------------------------------------
    // GET /status/{accountId}
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /status/{accountId} - found → 200 with KYC status response")
    void getKycStatus_found_returns200() throws Exception {
        KycRecord record = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId("CUST-001")
                .kycStatus(KycStatus.PENDING)
                .riskScore(0)
                .verificationSteps(new ArrayList<>())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        KycStatusResponse response = KycStatusResponse.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId("CUST-001")
                .kycStatus(KycStatus.PENDING)
                .riskScore(0)
                .build();

        when(kycApplicationService.getKycStatus(ACCOUNT_ID)).thenReturn(record);
        when(kycMapper.toStatusResponse(record)).thenReturn(response);

        mockMvc.perform(get(BASE_URL + "/status/" + ACCOUNT_ID)
                        .with(httpBasic("api_user", "api123")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.kycId").value(KYC_ID))
                .andExpect(jsonPath("$.accountId").value(ACCOUNT_ID))
                .andExpect(jsonPath("$.kycStatus").value("PENDING"));
    }

    @Test
    @DisplayName("GET /status/{accountId} - not found → 404 (RuntimeException mapped by GlobalExceptionHandler)")
    void getKycStatus_notFound_returns404() throws Exception {
        when(kycApplicationService.getKycStatus(ACCOUNT_ID))
                .thenThrow(new RuntimeException("KYC record not found for accountId: " + ACCOUNT_ID));

        mockMvc.perform(get(BASE_URL + "/status/" + ACCOUNT_ID)
                        .with(httpBasic("api_user", "api123")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /status/{accountId} - unauthenticated → 401")
    void getKycStatus_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get(BASE_URL + "/status/" + ACCOUNT_ID))
                .andExpect(status().isUnauthorized());
    }

    // -------------------------------------------------------------------------
    // POST /manual-review/{kycId}
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("POST /manual-review/{kycId} with KYC_OFFICER role → 200")
    void approveManualReview_kycOfficerRole_returns200() throws Exception {
        ManualReviewRequest request = ManualReviewRequest.builder()
                .reviewNotes("Documents verified, all checks passed")
                .build();

        KycRecord approvedRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId("CUST-001")
                .kycStatus(KycStatus.APPROVED)
                .riskScore(10)
                .reviewedBy("kyc_officer")
                .reviewedAt(LocalDateTime.now())
                .verificationSteps(new ArrayList<>())
                .build();

        KycRecordDto dto = KycRecordDto.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .kycStatus(KycStatus.APPROVED)
                .reviewedBy("kyc_officer")
                .build();

        when(kycApplicationService.approveManualReview(eq(KYC_ID), anyString())).thenReturn(approvedRecord);
        when(kycMapper.toDto(approvedRecord)).thenReturn(dto);

        mockMvc.perform(post(BASE_URL + "/manual-review/" + KYC_ID)
                        .with(httpBasic("kyc_officer", "officer123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kycId").value(KYC_ID))
                .andExpect(jsonPath("$.kycStatus").value("APPROVED"));
    }

    @Test
    @DisplayName("POST /manual-review/{kycId} with USER role → 403 (requires KYC_OFFICER)")
    void approveManualReview_userRole_returns403() throws Exception {
        ManualReviewRequest request = ManualReviewRequest.builder()
                .reviewNotes("Review notes")
                .build();

        mockMvc.perform(post(BASE_URL + "/manual-review/" + KYC_ID)
                        .with(httpBasic("api_user", "api123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /manual-review/{kycId} with invalid body (missing reviewNotes) → 400")
    void approveManualReview_invalidBody_returns400() throws Exception {
        ManualReviewRequest invalidRequest = new ManualReviewRequest();

        mockMvc.perform(post(BASE_URL + "/manual-review/" + KYC_ID)
                        .with(httpBasic("kyc_officer", "officer123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------------------
    // GET /records
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /records with ADMIN role → 200 with paged response")
    void getAllKycRecords_adminRole_returns200() throws Exception {
        KycRecord record = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .kycStatus(KycStatus.PENDING)
                .riskScore(0)
                .verificationSteps(new ArrayList<>())
                .build();
        KycRecordDto dto = KycRecordDto.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .kycStatus(KycStatus.PENDING)
                .build();

        Page<KycRecord> page = new PageImpl<>(List.of(record), PageRequest.of(0, 20), 1);
        when(kycApplicationService.getAllKycRecords(any())).thenReturn(page);
        when(kycMapper.toDto(record)).thenReturn(dto);

        mockMvc.perform(get(BASE_URL + "/records")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].kycId").value(KYC_ID));
    }

    @Test
    @DisplayName("GET /records with KYC_OFFICER role → 200")
    void getAllKycRecords_kycOfficerRole_returns200() throws Exception {
        Page<KycRecord> emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0);
        when(kycApplicationService.getAllKycRecords(any())).thenReturn(emptyPage);

        mockMvc.perform(get(BASE_URL + "/records")
                        .with(httpBasic("kyc_officer", "officer123")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /records with USER role → 403 (insufficient role for @PreAuthorize)")
    void getAllKycRecords_userRole_returns403() throws Exception {
        mockMvc.perform(get(BASE_URL + "/records")
                        .with(httpBasic("api_user", "api123")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /records - unauthenticated → 401")
    void getAllKycRecords_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get(BASE_URL + "/records"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /records with explicit pagination params (page=0, size=5) → 200")
    void getAllKycRecords_withPaginationParams_returns200() throws Exception {
        Page<KycRecord> emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 5), 0);
        when(kycApplicationService.getAllKycRecords(any())).thenReturn(emptyPage);

        mockMvc.perform(get(BASE_URL + "/records")
                        .param("page", "0")
                        .param("size", "5")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON));
    }

    // -------------------------------------------------------------------------
    // POST /{kycId}/documents
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("POST /{kycId}/documents → 200 with updated KycRecord")
    void submitDocument_authenticated_returns200() throws Exception {
        KycController.DocumentSubmitRequest request = new KycController.DocumentSubmitRequest(
                "PASSPORT", "https://s3.example.com/doc.jpg");

        KycRecord updatedRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .kycStatus(KycStatus.PENDING)
                .documentType("PASSPORT")
                .documentImageUrl("https://s3.example.com/doc.jpg")
                .riskScore(0)
                .verificationSteps(new ArrayList<>())
                .build();

        when(kycApplicationService.submitDocument(eq(KYC_ID), eq("PASSPORT"), anyString()))
                .thenReturn(updatedRecord);

        mockMvc.perform(post(BASE_URL + "/" + KYC_ID + "/documents")
                        .with(httpBasic("api_user", "api123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /{kycId}/documents - unauthenticated → 401")
    void submitDocument_unauthenticated_returns401() throws Exception {
        KycController.DocumentSubmitRequest request = new KycController.DocumentSubmitRequest(
                "PASSPORT", "https://s3.example.com/doc.jpg");

        mockMvc.perform(post(BASE_URL + "/" + KYC_ID + "/documents")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /manual-review/{kycId} - record not in MANUAL_REVIEW → 400 (IllegalStateException)")
    void approveManualReview_illegalState_returns400() throws Exception {
        ManualReviewRequest request = ManualReviewRequest.builder()
                .reviewNotes("Approval notes")
                .build();

        when(kycApplicationService.approveManualReview(eq(KYC_ID), anyString()))
                .thenThrow(new IllegalStateException("KYC record is not in MANUAL_REVIEW status"));

        mockMvc.perform(post(BASE_URL + "/manual-review/" + KYC_ID)
                        .with(httpBasic("kyc_officer", "officer123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}
