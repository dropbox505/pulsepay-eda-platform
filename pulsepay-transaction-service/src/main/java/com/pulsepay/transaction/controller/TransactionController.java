package com.pulsepay.transaction.controller;

import com.pulsepay.transaction.dto.request.BulkTransferRequest;
import com.pulsepay.transaction.dto.request.TransactionRequest;
import com.pulsepay.transaction.dto.response.ApiResponse;
import com.pulsepay.transaction.dto.response.TransactionResponse;
import com.pulsepay.transaction.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller exposing transaction management endpoints for initiating, querying, reversing, and bulk-transferring funds.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Transaction API", description = "Banking transaction operations — transfers, deposits, withdrawals")
public class TransactionController {

    private final TransactionService transactionService;

    /** Accepts a transaction request, validates it, and initiates processing with idempotency support. */
    @PostMapping
    @Operation(summary = "Initiate a transaction",
               description = "Creates and processes a new transaction. Supports idempotency via the idempotencyKey field.")
    public ResponseEntity<ApiResponse<TransactionResponse>> initiateTransaction(
            @Valid @RequestBody TransactionRequest request) {
        log.info("Initiating transaction: type={} amount={} source={}",
                request.getType(), request.getAmount(), request.getSourceAccountNumber());
        TransactionResponse response = transactionService.initiateTransaction(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Transaction initiated successfully", response));
    }

    /** Fetches a single transaction by its UUID and returns the full details. */
    @GetMapping("/{id}")
    @Operation(summary = "Get transaction by ID")
    public ResponseEntity<ApiResponse<TransactionResponse>> getTransaction(
            @PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(transactionService.getTransaction(id)));
    }

    /** Fetches a transaction using its human-readable reference number. */
    @GetMapping("/reference/{referenceNumber}")
    @Operation(summary = "Get transaction by reference number")
    public ResponseEntity<ApiResponse<TransactionResponse>> getByReference(
            @PathVariable String referenceNumber) {
        return ResponseEntity.ok(
                ApiResponse.success(transactionService.getTransactionByReference(referenceNumber)));
    }

    /** Returns paginated transaction history for an account, sorted by creation date descending. */
    @GetMapping("/account/{accountId}")
    @Operation(summary = "Get paginated transaction history for an account")
    public ResponseEntity<ApiResponse<Page<TransactionResponse>>> getAccountTransactions(
            @PathVariable UUID accountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, sortBy));
        Page<TransactionResponse> result = transactionService.getAccountTransactions(accountId, pageable);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /** Reverses a completed transaction by ID, applying compensating balance adjustments and publishing an event. */
    @PostMapping("/{id}/reverse")
    @Operation(summary = "Reverse a completed transaction",
               description = "Reverses a COMPLETED transaction by ID. Triggers compensating balance adjustments.")
    public ResponseEntity<ApiResponse<TransactionResponse>> reverseTransaction(
            @PathVariable UUID id,
            @RequestParam String reason) {
        log.info("Reversing transaction: id={} reason={}", id, reason);
        return ResponseEntity.ok(ApiResponse.success("Transaction reversed successfully",
                transactionService.reverseTransaction(id, reason)));
    }

    /** Processes a bulk transfer request, creating individual transactions for each target account. */
    @PostMapping("/bulk")
    @Operation(summary = "Process a bulk transfer",
               description = "Transfers from one source account to multiple target accounts in a single request.")
    public ResponseEntity<ApiResponse<List<TransactionResponse>>> bulkTransfer(
            @Valid @RequestBody BulkTransferRequest request) {
        log.info("Processing bulk transfer: source={} items={}",
                request.getSourceAccountNumber(), request.getItems().size());
        List<TransactionResponse> results = transactionService.processBulkTransfer(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Bulk transfer processed", results));
    }
}
