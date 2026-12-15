package com.pulsepay.account.domain.exception;

/**
 * Runtime exception thrown when a requested bank account cannot be found in the data store.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class AccountNotFoundException extends RuntimeException {

    /** Constructs an exception with a custom message. */
    public AccountNotFoundException(String message) {
        super(message);
    }

    /** Constructs an exception with a descriptive message based on the lookup field type. */
    public AccountNotFoundException(String accountId, boolean isAccountId) {
        super("Account not found with " + (isAccountId ? "accountId" : "accountNumber") + ": " + accountId);
    }
}
