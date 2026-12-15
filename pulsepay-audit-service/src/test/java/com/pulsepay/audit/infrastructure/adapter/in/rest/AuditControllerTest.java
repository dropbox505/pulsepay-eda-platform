package com.pulsepay.audit.infrastructure.adapter.in.rest;

import com.pulsepay.audit.application.dto.AuditLogPageResponse;
import com.pulsepay.audit.application.dto.AuditLogResponse;
import com.pulsepay.audit.application.mapper.AuditLogMapper;
import com.pulsepay.audit.application.service.AuditApplicationService;
import com.pulsepay.audit.domain.model.AuditLog;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuditController.class)
@ActiveProfiles("test")
class AuditControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuditApplicationService auditApplicationService;

    @MockitoBean
    private AuditLogMapper auditLogMapper;

    // -------------------------------------------------------------------------
    // GET /api/v1/audit/{aggregateId}
    // -------------------------------------------------------------------------

    @Test
    @WithMockUser
    void getAuditTrail_returnsPagedResult() throws Exception {
        AuditLog auditLog = buildAuditLog("audit-1", "account-123");
        AuditLogResponse response = buildAuditLogResponse("audit-1");
        Pageable pageable = PageRequest.of(0, 20);
        Page<AuditLog> page = new PageImpl<>(List.of(auditLog), pageable, 1);

        when(auditApplicationService.getAuditLogs(anyString(), any(Pageable.class))).thenReturn(page);
        when(auditLogMapper.toResponseList(any())).thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/audit/account-123")
                        .param("page", "0")
                        .param("size", "20")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.pageNumber", is(0)));
    }

    @Test
    @WithMockUser
    void getAuditTrail_emptyPage_returns200WithEmptyContent() throws Exception {
        Pageable pageable = PageRequest.of(0, 20);
        Page<AuditLog> emptyPage = new PageImpl<>(Collections.emptyList(), pageable, 0);

        when(auditApplicationService.getAuditLogs(anyString(), any(Pageable.class))).thenReturn(emptyPage);
        when(auditLogMapper.toResponseList(any())).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/audit/unknown-agg")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements", is(0)));
    }

    // -------------------------------------------------------------------------
    // GET /api/v1/audit/range
    // -------------------------------------------------------------------------

    @Test
    @WithMockUser
    void getAuditByDateRange_validRange_returns200() throws Exception {
        AuditLog auditLog = buildAuditLog("audit-1", "account-123");
        AuditLogResponse response = buildAuditLogResponse("audit-1");
        Pageable pageable = PageRequest.of(0, 20);
        Page<AuditLog> page = new PageImpl<>(List.of(auditLog), pageable, 1);

        when(auditApplicationService.getAuditLogsByDateRange(
                any(LocalDateTime.class), any(LocalDateTime.class), any(Pageable.class)))
                .thenReturn(page);
        when(auditLogMapper.toResponseList(any())).thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/audit/range")
                        .param("from", "2024-01-01T00:00:00")
                        .param("to", "2024-12-31T23:59:59")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    @WithMockUser
    void getAuditByDateRange_emptyResult_returns200() throws Exception {
        Pageable pageable = PageRequest.of(0, 20);
        Page<AuditLog> emptyPage = new PageImpl<>(Collections.emptyList(), pageable, 0);

        when(auditApplicationService.getAuditLogsByDateRange(
                any(LocalDateTime.class), any(LocalDateTime.class), any(Pageable.class)))
                .thenReturn(emptyPage);
        when(auditLogMapper.toResponseList(any())).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/audit/range")
                        .param("from", "2024-01-01T00:00:00")
                        .param("to", "2024-01-31T23:59:59")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    // -------------------------------------------------------------------------
    // GET /api/v1/audit/verify/{auditId}
    // -------------------------------------------------------------------------

    @Test
    @WithMockUser
    void verifyIntegrity_valid_returns200WithValidTrue() throws Exception {
        when(auditApplicationService.verifyIntegrity("audit-1")).thenReturn(true);

        mockMvc.perform(get("/api/v1/audit/verify/audit-1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.auditId", is("audit-1")))
                .andExpect(jsonPath("$.valid", is(true)));
    }

    @Test
    @WithMockUser
    void verifyIntegrity_invalid_returns200WithValidFalse() throws Exception {
        when(auditApplicationService.verifyIntegrity("audit-tampered")).thenReturn(false);

        mockMvc.perform(get("/api/v1/audit/verify/audit-tampered")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid", is(false)));
    }

    @Test
    @WithMockUser
    void verifyIntegrity_notFound_returns404() throws Exception {
        when(auditApplicationService.verifyIntegrity("missing"))
                .thenThrow(new NoSuchElementException("Audit log not found for auditId: missing"));

        mockMvc.perform(get("/api/v1/audit/verify/missing")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    // -------------------------------------------------------------------------
    // GET /api/v1/audit/event/{auditId}
    // -------------------------------------------------------------------------

    @Test
    @WithMockUser
    void getAuditLogById_found_returns200WithAuditLog() throws Exception {
        AuditLog auditLog = buildAuditLog("audit-1", "account-123");
        AuditLogResponse response = buildAuditLogResponse("audit-1");

        when(auditApplicationService.getAuditLogById("audit-1")).thenReturn(Optional.of(auditLog));
        when(auditLogMapper.toResponse(auditLog)).thenReturn(response);

        mockMvc.perform(get("/api/v1/audit/event/audit-1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.auditId", is("audit-1")));
    }

    @Test
    @WithMockUser
    void getAuditLogById_notFound_returns404() throws Exception {
        when(auditApplicationService.getAuditLogById("missing")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/audit/event/missing")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private AuditLog buildAuditLog(String auditId, String aggregateId) {
        return AuditLog.builder()
                .auditId(auditId)
                .eventType("AccountCreated")
                .aggregateType("Account")
                .aggregateId(aggregateId)
                .action("CREATE")
                .actorId("system")
                .newValue("{\"status\":\"ACTIVE\"}")
                .checksum("checksum-value")
                .eventTimestamp(LocalDateTime.now())
                .build();
    }

    private AuditLogResponse buildAuditLogResponse(String auditId) {
        return AuditLogResponse.builder()
                .id(UUID.randomUUID())
                .auditId(auditId)
                .eventType("AccountCreated")
                .aggregateId("account-123")
                .integrityValid(false)
                .eventTimestamp(LocalDateTime.now())
                .build();
    }

    // -------------------------------------------------------------------------
    // Additional tests
    // -------------------------------------------------------------------------

    @Test
    @WithMockUser
    void getAuditTrail_withCustomPageSize_returnsPaginationMetadata() throws Exception {
        Pageable pageable = PageRequest.of(1, 5);
        Page<AuditLog> page = new PageImpl<>(
                List.of(buildAuditLog("audit-1", "account-123")), pageable, 11);

        when(auditApplicationService.getAuditLogs(anyString(), any(Pageable.class))).thenReturn(page);
        when(auditLogMapper.toResponseList(any())).thenReturn(List.of(buildAuditLogResponse("audit-1")));

        mockMvc.perform(get("/api/v1/audit/account-123")
                        .param("page", "1")
                        .param("size", "5")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pageNumber", is(1)))
                .andExpect(jsonPath("$.pageSize", is(5)))
                .andExpect(jsonPath("$.totalElements", is(11)))
                .andExpect(jsonPath("$.totalPages", is(3)));
    }

    @Test
    @WithMockUser
    void getAuditByDateRange_missingFromParam_returns500() throws Exception {
        // MissingServletRequestParameterException falls to catch-all Exception handler → 500
        mockMvc.perform(get("/api/v1/audit/range")
                        .param("to", "2024-12-31T23:59:59")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isInternalServerError());
    }

    @Test
    @WithMockUser
    void getAuditByDateRange_missingToParam_returns500() throws Exception {
        // MissingServletRequestParameterException falls to catch-all Exception handler → 500
        mockMvc.perform(get("/api/v1/audit/range")
                        .param("from", "2024-01-01T00:00:00")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isInternalServerError());
    }

    @Test
    @WithMockUser
    void getAuditByDateRange_missingBothParams_returns500() throws Exception {
        // MissingServletRequestParameterException falls to catch-all Exception handler → 500
        mockMvc.perform(get("/api/v1/audit/range")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isInternalServerError());
    }

    @Test
    @WithMockUser
    void verifyIntegrity_unexpectedException_returns5xx() throws Exception {
        // AuditController only catches NoSuchElementException; other exceptions propagate as 500
        when(auditApplicationService.verifyIntegrity("audit-error"))
                .thenThrow(new RuntimeException("Unexpected DB error"));

        mockMvc.perform(get("/api/v1/audit/verify/audit-error")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().is5xxServerError());
    }
}
