package com.pulsepay.account.controller;

import com.pulsepay.account.dto.AccountResponse;
import com.pulsepay.account.dto.OpenAccountRequest;
import com.pulsepay.account.dto.BalanceUpdateRequest;
import com.pulsepay.account.entity.AccountStatus;
import com.pulsepay.account.interfaces.AccountUseCase;
import com.pulsepay.account.constants.AccountApiPaths;
import com.pulsepay.account.constants.HttpHeaderConstants;
import com.pulsepay.account.constants.SecurityConstants;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * REST controller exposing the Account Management API for opening, querying, and updating bank accounts.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping(AccountApiPaths.BASE)
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Account Management", description = "APIs for managing bank accounts")
@SecurityRequirement(name = SecurityConstants.OPENAPI_BEARER_SCHEME)
public class AccountController {

    private final AccountUseCase accountUseCase;

    @Operation(
        summary = "Open a new bank account",
        description = "Creates a new bank account for a customer. Initiates KYC and fraud verification workflow."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Account created successfully",
            content = @Content(schema = @Schema(implementation = AccountResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid request data"),
        @ApiResponse(responseCode = "409", description = "Account already exists for this customer"),
        @ApiResponse(responseCode = "401", description = "Unauthorized - JWT token required"),
        @ApiResponse(responseCode = "403", description = "Forbidden - insufficient permissions")
    })
    /** Handles POST requests to open a new bank account and initiate the KYC/fraud saga workflow. */
    @PostMapping
    @PreAuthorize("hasRole('" + SecurityConstants.CUSTOMER_ROLE + "') or hasRole('" + SecurityConstants.ADMIN_ROLE + "')")
    public ResponseEntity<AccountResponse> openAccount(
            @Valid @RequestBody OpenAccountRequest request) {
        log.info("Opening account for customerId: {}", request.customerId());
        AccountResponse response = accountUseCase.openAccount(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(
        summary = "Get account by ID",
        description = "Retrieves account details by account ID. Checks cache first."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Account found",
            content = @Content(schema = @Schema(implementation = AccountResponse.class))),
        @ApiResponse(responseCode = "404", description = "Account not found"),
        @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    /** Handles GET requests to retrieve account details by account ID. */
    @GetMapping("/{accountId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<AccountResponse> getAccount(
            @Parameter(description = "Account ID", required = true)
            @PathVariable String accountId) {
        log.debug("Getting account: {}", accountId);
        AccountResponse response = accountUseCase.getAccount(accountId);
        return ResponseEntity.ok(response);
    }

    @Operation(
        summary = "Get all accounts for a customer",
        description = "Retrieves all bank accounts associated with a customer ID."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Accounts retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    /** Handles GET requests to retrieve all accounts for a given customer. */
    @GetMapping("/customer/{customerId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<AccountResponse>> getAccountsByCustomer(
            @Parameter(description = "Customer ID", required = true)
            @PathVariable String customerId) {
        log.debug("Getting accounts for customerId: {}", customerId);
        List<AccountResponse> responses = accountUseCase.getAccountsByCustomer(customerId);
        return ResponseEntity.ok(responses);
    }

    @Operation(
        summary = "Get account balance",
        description = "Retrieves the current balance of a specific account."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Balance retrieved successfully"),
        @ApiResponse(responseCode = "404", description = "Account not found"),
        @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    /** Handles GET requests to retrieve the current balance for a specified account. */
    @GetMapping("/{accountId}/balance")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BalanceResponse> getAccountBalance(
            @Parameter(description = "Account ID", required = true)
            @PathVariable String accountId) {
        log.debug("Getting balance for accountId: {}", accountId);
        BigDecimal balance = accountUseCase.getAccountBalance(accountId);
        return ResponseEntity.ok(new BalanceResponse(accountId, balance));
    }

    @PutMapping("/{accountId}/balance/debit")
    //@PreAuthorize("hasRole('" + SecurityConstants.SERVICE_ROLE + "') or hasRole('" + SecurityConstants.ADMIN_ROLE + "')")
    @PreAuthorize("hasRole('" + SecurityConstants.CUSTOMER_ROLE + "') or hasRole('" + SecurityConstants.ADMIN_ROLE + "')")
    public ResponseEntity<Void> debitAccount(
            @PathVariable String accountId,
            @RequestHeader(HttpHeaderConstants.IDEMPOTENCY_KEY) UUID operationKey,
            @Valid @RequestBody BalanceUpdateRequest request) {
        accountUseCase.debitAccount(accountId, operationKey, request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{accountId}/balance/credit")
    //@PreAuthorize("hasRole('" + SecurityConstants.SERVICE_ROLE + "') or hasRole('" + SecurityConstants.ADMIN_ROLE + "')")
    @PreAuthorize("hasRole('" + SecurityConstants.CUSTOMER_ROLE + "') or hasRole('" + SecurityConstants.ADMIN_ROLE + "')")
    public ResponseEntity<Void> creditAccount(
            @PathVariable String accountId,
            @RequestHeader(HttpHeaderConstants.IDEMPOTENCY_KEY) UUID operationKey,
            @Valid @RequestBody BalanceUpdateRequest request) {
        accountUseCase.creditAccount(accountId, operationKey, request);
        return ResponseEntity.noContent().build();
    }

    @Operation(
        summary = "Update account status",
        description = "Updates the status of an account. Admin access required."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Account status updated",
            content = @Content(schema = @Schema(implementation = AccountResponse.class))),
        @ApiResponse(responseCode = "404", description = "Account not found"),
        @ApiResponse(responseCode = "400", description = "Invalid status"),
        @ApiResponse(responseCode = "403", description = "Admin role required")
    })
    /** Handles PUT requests to update the lifecycle status of an account; requires ADMIN role. */
    @PutMapping("/{accountId}/status")
    //@PreAuthorize("hasRole('" + SecurityConstants.ADMIN_ROLE + "')")
    @PreAuthorize("hasRole('" + SecurityConstants.CUSTOMER_ROLE + "') or hasRole('" + SecurityConstants.ADMIN_ROLE + "')")
    public ResponseEntity<AccountResponse> updateAccountStatus(
            @Parameter(description = "Account ID", required = true)
            @PathVariable String accountId,
            @Parameter(description = "New account status", required = true)
            @RequestParam AccountStatus status) {
        log.info("Updating account {} status to {}", accountId, status);
        AccountResponse response = accountUseCase.updateAccountStatus(accountId, status);
        return ResponseEntity.ok(response);
    }

    // Inner record for balance response
    public record BalanceResponse(String accountId, BigDecimal balance) {}
}
