package com.pulsepay.fraud.infrastructure.adapter.in.rest;

import com.pulsepay.fraud.application.service.FraudApplicationService;
import com.pulsepay.fraud.domain.model.FraudRecord;
import com.pulsepay.fraud.domain.model.FraudRule;
import com.pulsepay.fraud.infrastructure.dto.FraudAssessmentResponse;
import com.pulsepay.fraud.infrastructure.dto.FraudRecordDto;
import com.pulsepay.fraud.infrastructure.dto.FraudRuleDto;
import com.pulsepay.fraud.infrastructure.dto.FraudRuleRequest;
import com.pulsepay.fraud.infrastructure.mapper.FraudMapper;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller exposing fraud detection API endpoints for assessment retrieval, record listing, and rule management.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/fraud")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Fraud Detection", description = "API for fraud assessment and management")
@SecurityRequirement(name = "bearerAuth")
public class FraudController {

    private final FraudApplicationService fraudApplicationService;
    private final FraudMapper fraudMapper;

    /** Retrieves the fraud assessment result for the specified account identifier. */
    @GetMapping("/assessment/{accountId}")
    @Operation(summary = "Get fraud assessment", description = "Retrieve fraud assessment for a given account ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Fraud assessment retrieved"),
            @ApiResponse(responseCode = "404", description = "Fraud record not found"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<FraudAssessmentResponse> getFraudAssessment(
            @Parameter(description = "Account ID", required = true)
            @PathVariable String accountId) {
        log.info("GET /api/v1/fraud/assessment/{}", accountId);
        FraudRecord record = fraudApplicationService.getFraudAssessment(accountId);
        return ResponseEntity.ok(fraudMapper.toAssessmentResponse(record));
    }

    /** Returns a paginated list of all fraud records, accessible only to ADMIN or FRAUD_ANALYST roles. */
    @GetMapping("/records")
    @PreAuthorize("hasAnyRole('ADMIN', 'FRAUD_ANALYST')")
    @Operation(summary = "Get all fraud records", description = "Retrieve paginated list of all fraud records")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Records retrieved"),
            @ApiResponse(responseCode = "403", description = "Insufficient permissions")
    })
    public ResponseEntity<Page<FraudRecordDto>> getAllFraudRecords(
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        log.info("GET /api/v1/fraud/records page={}", pageable.getPageNumber());
        Page<FraudRecord> page = fraudApplicationService.getAllFraudRecords(pageable);
        return ResponseEntity.ok(page.map(fraudMapper::toDto));
    }

    /** Creates a new fraud detection rule; restricted to users with the ADMIN role. */
    @PostMapping("/rules")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create fraud rule", description = "Create a new fraud detection rule")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Rule created"),
            @ApiResponse(responseCode = "400", description = "Invalid request"),
            @ApiResponse(responseCode = "403", description = "Insufficient permissions")
    })
    public ResponseEntity<FraudRuleDto> createFraudRule(
            @Valid @RequestBody FraudRuleRequest request) {
        log.info("POST /api/v1/fraud/rules - creating rule: {}", request.getRuleName());
        FraudRule rule = fraudApplicationService.createFraudRule(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(fraudMapper.toRuleDto(rule));
    }
}
