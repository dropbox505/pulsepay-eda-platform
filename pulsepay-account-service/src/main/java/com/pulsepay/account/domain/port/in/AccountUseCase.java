package com.pulsepay.account.domain.port.in;

import com.pulsepay.account.domain.model.AccountStatus;
import com.pulsepay.account.interfaces.dto.AccountResponse;
import com.pulsepay.account.interfaces.dto.OpenAccountRequest;

import java.math.BigDecimal;
import java.util.List;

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
}
