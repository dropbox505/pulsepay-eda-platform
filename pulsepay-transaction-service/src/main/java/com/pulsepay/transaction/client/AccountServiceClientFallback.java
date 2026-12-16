package com.pulsepay.transaction.client;

import com.pulsepay.transaction.exception.ServiceUnavailableException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Resilience4j fallback factory for AccountServiceClient providing fallback responses when the Account Service is down.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Component
public class AccountServiceClientFallback implements FallbackFactory<AccountServiceClient> {

    /** Creates a fallback AccountServiceClient implementation that throws or returns default values on failure. */
    @Override
    public AccountServiceClient create(Throwable cause) {
        return new AccountServiceClient() {
            @Override
            public AccountInfo getAccount(UUID accountId) {
                throw new ServiceUnavailableException(
                        "Account service unavailable: " + cause.getMessage());
            }

            @Override
            public AccountDetailResponse getAccountDetail(UUID accountId) {
                // Return minimal fallback so PDF generation still works
                return AccountDetailResponse.builder()
                        .id(accountId)
                        .accountNumber("UNAVAILABLE")
                        .accountType("SAVINGS")
                        .branchCode("N/A")
                        .ifscCode("N/A")
                        .customer(AccountDetailResponse.CustomerDetail.builder()
                                .customerId("N/A")
                                .firstName("Account")
                                .lastName("Holder")
                                .email("N/A")
                                .phone("N/A")
                                .build())
                        .build();
            }

            @Override
            public void debitAccount(UUID accountId, UUID idempotencyKey, BalanceUpdateRequest request) {
                throw new ServiceUnavailableException(
                        "Account service unavailable for debit: " + cause.getMessage());
            }

            @Override
            public void creditAccount(UUID accountId, UUID idempotencyKey, BalanceUpdateRequest request) {
                throw new ServiceUnavailableException(
                        "Account service unavailable for credit: " + cause.getMessage());
            }
        };
    }
}
