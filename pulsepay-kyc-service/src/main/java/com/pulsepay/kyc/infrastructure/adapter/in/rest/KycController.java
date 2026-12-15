package com.pulsepay.kyc.infrastructure.adapter.in.rest;

import com.pulsepay.kyc.application.service.KycApplicationService;
import com.pulsepay.kyc.domain.model.KycRecord;
import com.pulsepay.kyc.infrastructure.dto.KycRecordDto;
import com.pulsepay.kyc.infrastructure.dto.KycStatusResponse;
import com.pulsepay.kyc.infrastructure.dto.ManualReviewRequest;
import com.pulsepay.kyc.infrastructure.mapper.KycMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller exposing KYC management endpoints including status retrieval, document submission, and manual review approval.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/kyc")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "KYC Management", description = "API for KYC status management and manual review")
@SecurityRequirement(name = "bearerAuth")
public class KycController {

    private final KycApplicationService kycApplicationService;
    private final KycMapper kycMapper;

    /** Simple DTO record carrying the document type and URL for a document submission request. */
    public record DocumentSubmitRequest(String documentType, String documentUrl) {}

    /** Retrieves the KYC verification status for the specified account. */
    @GetMapping("/status/{accountId}")
    @Operation(summary = "Get KYC status", description = "Retrieve KYC status for a given account ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "KYC status retrieved successfully"),
            @ApiResponse(responseCode = "404", description = "KYC record not found"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<KycStatusResponse> getKycStatus(
            @Parameter(description = "Account ID", required = true)
            @PathVariable String accountId) {
        log.info("GET /api/v1/kyc/status/{}", accountId);
        KycRecord kycRecord = kycApplicationService.getKycStatus(accountId);
        return ResponseEntity.ok(kycMapper.toStatusResponse(kycRecord));
    }

    /** Approves a KYC manual review for the specified KYC ID, restricted to KYC_OFFICER role. */
    @PostMapping("/manual-review/{kycId}")
    @PreAuthorize("hasRole('KYC_OFFICER')")
    @Operation(summary = "Approve manual review", description = "Approve a KYC record that is in MANUAL_REVIEW status")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Manual review approved"),
            @ApiResponse(responseCode = "400", description = "KYC record not in MANUAL_REVIEW status"),
            @ApiResponse(responseCode = "403", description = "Insufficient permissions"),
            @ApiResponse(responseCode = "404", description = "KYC record not found")
    })
    public ResponseEntity<KycRecordDto> approveManualReview(
            @Parameter(description = "KYC ID", required = true)
            @PathVariable String kycId,
            @Valid @RequestBody ManualReviewRequest request,
            Authentication authentication) {
        log.info("POST /api/v1/kyc/manual-review/{} by {}", kycId, authentication.getName());
        KycRecord kycRecord = kycApplicationService.approveManualReview(kycId, authentication.getName());
        return ResponseEntity.ok(kycMapper.toDto(kycRecord));
    }

    /** Submits a document for the specified KYC record and triggers document-uploaded event publishing. */
    @PostMapping("/{kycId}/documents")
    @Operation(summary = "Submit KYC document", description = "Submit a document for a KYC record")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Document submitted successfully"),
            @ApiResponse(responseCode = "404", description = "KYC record not found"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<KycRecord> submitDocument(
            @Parameter(description = "KYC ID", required = true)
            @PathVariable String kycId,
            @RequestBody DocumentSubmitRequest request) {
        log.info("POST /api/v1/kyc/{}/documents documentType={}", kycId, request.documentType());
        KycRecord updated = kycApplicationService.submitDocument(kycId, request.documentType(), request.documentUrl());
        return ResponseEntity.ok(updated);
    }

    /** Returns a paginated list of all KYC records, accessible to ADMIN and KYC_OFFICER roles. */
    @GetMapping("/records")
    @PreAuthorize("hasAnyRole('ADMIN', 'KYC_OFFICER')")
    @Operation(summary = "Get all KYC records", description = "Retrieve paginated list of all KYC records")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Records retrieved successfully"),
            @ApiResponse(responseCode = "403", description = "Insufficient permissions")
    })
    public ResponseEntity<Page<KycRecordDto>> getAllKycRecords(
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        log.info("GET /api/v1/kyc/records page={}", pageable.getPageNumber());
        Page<KycRecord> page = kycApplicationService.getAllKycRecords(pageable);
        return ResponseEntity.ok(page.map(kycMapper::toDto));
    }
}
