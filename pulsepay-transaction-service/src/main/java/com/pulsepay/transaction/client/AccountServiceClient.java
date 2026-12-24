package com.pulsepay.transaction.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

/**
 * Feign client interface for communicating with the pulsepay-account-service to retrieve account info and update balances.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@FeignClient(
    name = "pulsepay-account-service",
    url = "${pulsepay.services.account.url:http://localhost:8081}",
    fallbackFactory = AccountServiceClientFallback.class
)
public interface AccountServiceClient {

    /** Retrieves basic account information by account UUID from the Account Service. */
    @CircuitBreaker(name = "account-service")
    @GetMapping("/api/v1/accounts/{accountId}")
    AccountInfo getAccount(@PathVariable("accountId") UUID accountId);

    /** Retrieves full account details including customer info by account UUID for receipt generation. */
    @CircuitBreaker(name = "account-service")
    @GetMapping("/api/v1/accounts/{accountId}/detail")
    AccountDetailResponse getAccountDetail(@PathVariable("accountId") UUID accountId);

    /** Sends a debit request to reduce the balance of the specified account. */
    @CircuitBreaker(name = "account-service")
    @PutMapping("/api/v1/accounts/{accountId}/balance/debit")
    void debitAccount(@PathVariable("accountId") UUID accountId,
                      @RequestHeader("Idempotency-Key") UUID idempotencyKey,
                      @RequestBody BalanceUpdateRequest request);

    /** Sends a credit request to increase the balance of the specified account. */
    @CircuitBreaker(name = "account-service")
    @PutMapping("/api/v1/accounts/{accountId}/balance/credit")
    void creditAccount(@PathVariable("accountId") UUID accountId,
                       @RequestHeader("Idempotency-Key") UUID idempotencyKey,
                       @RequestBody BalanceUpdateRequest request);

    default void debitAccount(UUID accountId, BalanceUpdateRequest request) {
        debitAccount(accountId, UUID.randomUUID(), request);
    }

    default void creditAccount(UUID accountId, BalanceUpdateRequest request) {
        creditAccount(accountId, UUID.randomUUID(), request);
    }
}
