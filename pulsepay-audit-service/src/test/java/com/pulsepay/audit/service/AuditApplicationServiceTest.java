package com.pulsepay.audit.service;

import com.pulsepay.audit.model.AuditLog;
import com.pulsepay.audit.repository.AuditLogRepository;
import com.pulsepay.audit.service.AuditApplicationService;
import com.pulsepay.audit.service.ChecksumService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditApplicationServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private ChecksumService checksumService;

    @InjectMocks
    private AuditApplicationService auditApplicationService;

    private AuditLog sampleAuditLog;
    private static final String AUDIT_ID = "audit-001";
    private static final String AGGREGATE_ID = "account-123";

    @BeforeEach
    void setUp() {
        sampleAuditLog = buildAuditLog(AUDIT_ID, AGGREGATE_ID);
    }

    // -------------------------------------------------------------------------
    // createAuditLog tests
    // -------------------------------------------------------------------------

    @Test
    void createAuditLog_success_savesAndReturnsAuditLog() {
        when(auditLogRepository.existsByAuditId(AUDIT_ID)).thenReturn(false);
        when(auditLogRepository.save(sampleAuditLog)).thenReturn(sampleAuditLog);

        AuditLog result = auditApplicationService.createAuditLog(sampleAuditLog);

        assertThat(result).isSameAs(sampleAuditLog);
        verify(auditLogRepository).save(sampleAuditLog);
    }

    @Test
    void createAuditLog_duplicate_throwsIllegalStateException() {
        when(auditLogRepository.existsByAuditId(AUDIT_ID)).thenReturn(true);

        assertThatThrownBy(() -> auditApplicationService.createAuditLog(sampleAuditLog))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(AUDIT_ID);

        verify(auditLogRepository, never()).save(any());
    }

    // -------------------------------------------------------------------------
    // getAuditLogs tests
    // -------------------------------------------------------------------------

    @Test
    void getAuditLogs_returnsPaginatedResults() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<AuditLog> page = new PageImpl<>(List.of(sampleAuditLog), pageable, 1);

        when(auditLogRepository.findByAggregateId(AGGREGATE_ID, pageable)).thenReturn(page);

        Page<AuditLog> result = auditApplicationService.getAuditLogs(AGGREGATE_ID, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1L);
        verify(auditLogRepository).findByAggregateId(AGGREGATE_ID, pageable);
    }

    @Test
    void getAuditLogs_noResults_returnsEmptyPage() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<AuditLog> emptyPage = new PageImpl<>(Collections.emptyList(), pageable, 0);

        when(auditLogRepository.findByAggregateId("unknown-agg", pageable)).thenReturn(emptyPage);

        Page<AuditLog> result = auditApplicationService.getAuditLogs("unknown-agg", pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isEqualTo(0L);
    }

    // -------------------------------------------------------------------------
    // getAuditLogsByDateRange tests
    // -------------------------------------------------------------------------

    @Test
    void getAuditLogsByDateRange_returnsPaginatedResultsWithinRange() {
        LocalDateTime from = LocalDateTime.of(2024, 1, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2024, 12, 31, 23, 59);
        Pageable pageable = PageRequest.of(0, 20);
        Page<AuditLog> page = new PageImpl<>(List.of(sampleAuditLog), pageable, 1);

        when(auditLogRepository.findByCreatedAtBetween(from, to, pageable)).thenReturn(page);

        Page<AuditLog> result = auditApplicationService.getAuditLogsByDateRange(from, to, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(auditLogRepository).findByCreatedAtBetween(from, to, pageable);
    }

    // -------------------------------------------------------------------------
    // getAuditLogById tests
    // -------------------------------------------------------------------------

    @Test
    void getAuditLogById_found_returnsOptionalWithAuditLog() {
        when(auditLogRepository.findByAuditId(AUDIT_ID)).thenReturn(Optional.of(sampleAuditLog));

        Optional<AuditLog> result = auditApplicationService.getAuditLogById(AUDIT_ID);

        assertThat(result).isPresent();
        assertThat(result.get().getAuditId()).isEqualTo(AUDIT_ID);
    }

    @Test
    void getAuditLogById_notFound_returnsEmptyOptional() {
        when(auditLogRepository.findByAuditId("missing-id")).thenReturn(Optional.empty());

        Optional<AuditLog> result = auditApplicationService.getAuditLogById("missing-id");

        assertThat(result).isEmpty();
    }

    // -------------------------------------------------------------------------
    // verifyIntegrity tests
    // -------------------------------------------------------------------------

    @Test
    void verifyIntegrity_valid_checksumMatches_returnsTrue() {
        when(auditLogRepository.findByAuditId(AUDIT_ID)).thenReturn(Optional.of(sampleAuditLog));
        when(checksumService.verifyChecksum(
                anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(true);

        boolean result = auditApplicationService.verifyIntegrity(AUDIT_ID);

        assertThat(result).isTrue();
    }

    @Test
    void verifyIntegrity_invalid_checksumMismatch_returnsFalse() {
        when(auditLogRepository.findByAuditId(AUDIT_ID)).thenReturn(Optional.of(sampleAuditLog));
        when(checksumService.verifyChecksum(
                anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(false);

        boolean result = auditApplicationService.verifyIntegrity(AUDIT_ID);

        assertThat(result).isFalse();
    }

    @Test
    void verifyIntegrity_notFound_throwsNoSuchElementException() {
        when(auditLogRepository.findByAuditId("does-not-exist")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> auditApplicationService.verifyIntegrity("does-not-exist"))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("does-not-exist");

        verifyNoInteractions(checksumService);
    }

    @Test
    void verifyIntegrity_nullEventTimestamp_handledGracefully() {
        // AuditLog with null eventTimestamp → eventTimestamp.toString() → ""
        AuditLog logWithNullTimestamp = AuditLog.builder()
                .auditId(AUDIT_ID)
                .eventType("AccountCreated")
                .aggregateId(AGGREGATE_ID)
                .newValue("{\"status\":\"ACTIVE\"}")
                .checksum("some-checksum")
                .eventTimestamp(null)
                .build();

        when(auditLogRepository.findByAuditId(AUDIT_ID)).thenReturn(Optional.of(logWithNullTimestamp));
        when(checksumService.verifyChecksum(
                anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(true);

        boolean result = auditApplicationService.verifyIntegrity(AUDIT_ID);

        assertThat(result).isTrue();
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    private AuditLog buildAuditLog(String auditId, String aggregateId) {
        return AuditLog.builder()
                .auditId(auditId)
                .eventType("AccountCreated")
                .aggregateType("Account")
                .aggregateId(aggregateId)
                .action("CREATE")
                .actorId("system")
                .actorType("SERVICE")
                .newValue("{\"status\":\"ACTIVE\"}")
                .correlationId(UUID.randomUUID().toString())
                .eventTimestamp(LocalDateTime.now())
                .checksum("abc123checksum")
                .build();
    }

    // -------------------------------------------------------------------------
    // createAuditLog — additional edge cases
    // -------------------------------------------------------------------------

    @Test
    void createAuditLog_withNullAuditId_checksExistenceAndSaves() {
        AuditLog logWithNullId = AuditLog.builder()
                .auditId(null)
                .eventType("AccountCreated")
                .aggregateId(AGGREGATE_ID)
                .newValue("{}")
                .build();

        when(auditLogRepository.existsByAuditId(null)).thenReturn(false);
        when(auditLogRepository.save(logWithNullId)).thenReturn(logWithNullId);

        AuditLog result = auditApplicationService.createAuditLog(logWithNullId);

        assertThat(result).isSameAs(logWithNullId);
        verify(auditLogRepository).save(logWithNullId);
    }

    @Test
    void createAuditLog_withNullEventType_savesSuccessfully() {
        AuditLog logWithNullEventType = AuditLog.builder()
                .auditId("audit-null-event")
                .eventType(null)
                .aggregateId(AGGREGATE_ID)
                .newValue("{}")
                .build();

        when(auditLogRepository.existsByAuditId("audit-null-event")).thenReturn(false);
        when(auditLogRepository.save(logWithNullEventType)).thenReturn(logWithNullEventType);

        AuditLog result = auditApplicationService.createAuditLog(logWithNullEventType);

        assertThat(result).isSameAs(logWithNullEventType);
    }

    @Test
    void createAuditLog_veryLargePayload_savesSuccessfully() {
        String largePayload = "{\"data\":\"" + "x".repeat(100_000) + "\"}";
        AuditLog logWithLargePayload = AuditLog.builder()
                .auditId("audit-large")
                .eventType("AccountCreated")
                .aggregateId(AGGREGATE_ID)
                .newValue(largePayload)
                .build();

        when(auditLogRepository.existsByAuditId("audit-large")).thenReturn(false);
        when(auditLogRepository.save(logWithLargePayload)).thenReturn(logWithLargePayload);

        AuditLog result = auditApplicationService.createAuditLog(logWithLargePayload);

        assertThat(result).isSameAs(logWithLargePayload);
    }

    // -------------------------------------------------------------------------
    // getAuditLogs — additional edge cases
    // -------------------------------------------------------------------------

    @Test
    void getAuditLogs_withLargePageSize_delegatesToRepository() {
        Pageable pageable = PageRequest.of(0, 100);
        Page<AuditLog> page = new PageImpl<>(List.of(sampleAuditLog), pageable, 1);

        when(auditLogRepository.findByAggregateId(AGGREGATE_ID, pageable)).thenReturn(page);

        Page<AuditLog> result = auditApplicationService.getAuditLogs(AGGREGATE_ID, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(auditLogRepository).findByAggregateId(AGGREGATE_ID, pageable);
    }

    @Test
    void getAuditLogs_emptyAggregateId_delegatesToRepository() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<AuditLog> emptyPage = new PageImpl<>(Collections.emptyList(), pageable, 0);

        when(auditLogRepository.findByAggregateId("", pageable)).thenReturn(emptyPage);

        Page<AuditLog> result = auditApplicationService.getAuditLogs("", pageable);

        assertThat(result.getContent()).isEmpty();
    }

    // -------------------------------------------------------------------------
    // getAuditLogsByDateRange — additional edge cases
    // -------------------------------------------------------------------------

    @Test
    void getAuditLogsByDateRange_sameStartAndEnd_delegatesToRepository() {
        LocalDateTime instant = LocalDateTime.of(2024, 6, 15, 12, 0, 0);
        Pageable pageable = PageRequest.of(0, 20);
        Page<AuditLog> page = new PageImpl<>(List.of(sampleAuditLog), pageable, 1);

        when(auditLogRepository.findByCreatedAtBetween(instant, instant, pageable)).thenReturn(page);

        Page<AuditLog> result = auditApplicationService.getAuditLogsByDateRange(instant, instant, pageable);

        assertThat(result.getContent()).hasSize(1);
    }

    @Test
    void getAuditLogsByDateRange_endBeforeStart_delegatesToRepositoryWithoutValidation() {
        LocalDateTime start = LocalDateTime.of(2024, 12, 31, 23, 59);
        LocalDateTime end   = LocalDateTime.of(2024, 1, 1, 0, 0);
        Pageable pageable = PageRequest.of(0, 20);
        Page<AuditLog> emptyPage = new PageImpl<>(Collections.emptyList(), pageable, 0);

        // Service does not validate range order — delegates to repository
        when(auditLogRepository.findByCreatedAtBetween(start, end, pageable)).thenReturn(emptyPage);

        Page<AuditLog> result = auditApplicationService.getAuditLogsByDateRange(start, end, pageable);

        assertThat(result.getContent()).isEmpty();
    }

    // -------------------------------------------------------------------------
    // verifyIntegrity — additional edge cases
    // -------------------------------------------------------------------------

    @Test
    void verifyIntegrity_emptyChecksum_returnsFalse() {
        AuditLog logWithEmptyChecksum = AuditLog.builder()
                .auditId(AUDIT_ID)
                .eventType("AccountCreated")
                .aggregateId(AGGREGATE_ID)
                .newValue("{}")
                .checksum("")
                .eventTimestamp(LocalDateTime.now())
                .build();

        when(auditLogRepository.findByAuditId(AUDIT_ID)).thenReturn(Optional.of(logWithEmptyChecksum));
        when(checksumService.verifyChecksum(
                eq(""),
                anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(false);

        boolean result = auditApplicationService.verifyIntegrity(AUDIT_ID);

        assertThat(result).isFalse();
    }

    // -------------------------------------------------------------------------
    // getAuditLogById — additional edge cases
    // -------------------------------------------------------------------------

    @Test
    void getAuditLogById_emptyId_returnsEmptyOptional() {
        when(auditLogRepository.findByAuditId("")).thenReturn(Optional.empty());

        Optional<AuditLog> result = auditApplicationService.getAuditLogById("");

        assertThat(result).isEmpty();
    }
}
