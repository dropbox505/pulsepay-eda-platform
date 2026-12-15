package com.pulsepay.audit.infrastructure.adapter.in.rest;

import com.pulsepay.audit.application.dto.AuditLogPageResponse;
import com.pulsepay.audit.application.dto.AuditLogResponse;
import com.pulsepay.audit.application.dto.IntegrityVerificationResponse;
import com.pulsepay.audit.application.mapper.AuditLogMapper;
import com.pulsepay.audit.application.service.AuditApplicationService;
import com.pulsepay.audit.domain.model.AuditLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.NoSuchElementException;

/**
 * REST controller exposing the audit trail API for querying and verifying immutable audit log records.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/audit")
@RequiredArgsConstructor
@Tag(name = "Audit", description = "Immutable audit trail management")
public class AuditController {

    private final AuditApplicationService auditApplicationService;
    private final AuditLogMapper auditLogMapper;

    /** Returns a paginated audit trail for the given aggregate (e.g., account, customer). */
    @Operation(summary = "Get audit trail for a given aggregate (account, etc.)")
    @GetMapping("/{aggregateId}")
    public ResponseEntity<AuditLogPageResponse> getAuditTrail(
            @PathVariable String aggregateId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<AuditLog> auditPage = auditApplicationService.getAuditLogs(aggregateId, pageable);

        AuditLogPageResponse response = AuditLogPageResponse.builder()
                .content(auditLogMapper.toResponseList(auditPage.getContent()))
                .pageNumber(auditPage.getNumber())
                .pageSize(auditPage.getSize())
                .totalElements(auditPage.getTotalElements())
                .totalPages(auditPage.getTotalPages())
                .first(auditPage.isFirst())
                .last(auditPage.isLast())
                .build();

        return ResponseEntity.ok(response);
    }

    /** Returns a paginated list of audit logs whose creation timestamp falls within the given date/time range. */
    @Operation(summary = "Get audit logs within a date/time range")
    @GetMapping("/range")
    public ResponseEntity<AuditLogPageResponse> getAuditByDateRange(
            @Parameter(description = "ISO date-time, e.g. 2024-01-01T00:00:00")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @Parameter(description = "ISO date-time, e.g. 2024-12-31T23:59:59")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<AuditLog> auditPage = auditApplicationService.getAuditLogsByDateRange(from, to, pageable);

        AuditLogPageResponse response = AuditLogPageResponse.builder()
                .content(auditLogMapper.toResponseList(auditPage.getContent()))
                .pageNumber(auditPage.getNumber())
                .pageSize(auditPage.getSize())
                .totalElements(auditPage.getTotalElements())
                .totalPages(auditPage.getTotalPages())
                .first(auditPage.isFirst())
                .last(auditPage.isLast())
                .build();

        return ResponseEntity.ok(response);
    }

    /** Verifies the SHA-256 checksum of the specified audit log and returns the integrity status. */
    @Operation(summary = "Verify the integrity (SHA-256 checksum) of a single audit log")
    @GetMapping("/verify/{auditId}")
    public ResponseEntity<IntegrityVerificationResponse> verifyIntegrity(@PathVariable String auditId) {
        try {
            boolean valid = auditApplicationService.verifyIntegrity(auditId);
            IntegrityVerificationResponse response = IntegrityVerificationResponse.builder()
                    .auditId(auditId)
                    .valid(valid)
                    .message(valid ? "Integrity check passed — record is unmodified"
                            : "Integrity check FAILED — record may have been tampered with")
                    .checkedAt(LocalDateTime.now())
                    .build();
            return ResponseEntity.ok(response);
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /** Retrieves a single audit log record by its application-level unique audit identifier. */
    @Operation(summary = "Get a single audit log by its auditId")
    @GetMapping("/event/{auditId}")
    public ResponseEntity<AuditLogResponse> getAuditLogById(@PathVariable String auditId) {
        return auditApplicationService.getAuditLogById(auditId)
                .map(auditLogMapper::toResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
