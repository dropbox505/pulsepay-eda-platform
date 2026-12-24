package com.pulsepay.account.interfaces;

import com.pulsepay.account.dto.AccountResponse;
import com.pulsepay.account.dto.OpenAccountRequest;
import com.pulsepay.account.dto.BalanceUpdateRequest;
import com.pulsepay.account.entity.AccountStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Inbound port defining the primary use-case operations available for bank account management.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public interface AccountUseCase {

    /** Opens a new bank account for the given customer based on the provided request. */
    AccountResponse openAccount(OpenAccountRequest request);

    /** Retrieves account details by the unique account identifier. */
    AccountResponse getAccount(String accountId);

    /** Retrieves all accounts associated with the specified customer. */
    List<AccountResponse> getAccountsByCustomer(String customerId);

    /** Updates the lifecycle status of an existing account. */
    AccountResponse updateAccountStatus(String accountId, AccountStatus status);

    /** Returns the current monetary balance for the specified account. */
    BigDecimal getAccountBalance(String accountId);

    /** Atomically debits an account using an idempotency key. */
    void debitAccount(String accountId, UUID operationKey, BalanceUpdateRequest request);

    /** Atomically credits an account using an idempotency key. */
    void creditAccount(String accountId, UUID operationKey, BalanceUpdateRequest request);
}
