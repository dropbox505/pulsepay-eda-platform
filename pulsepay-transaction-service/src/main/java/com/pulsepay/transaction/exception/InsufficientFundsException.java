package com.pulsepay.transaction.exception;

/**
 * Exception thrown when the source account does not have sufficient funds to complete the transaction.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class InsufficientFundsException extends TransactionException {

    /** Constructs an InsufficientFundsException with the given message and INSUFFICIENT_FUNDS error code. */
    public InsufficientFundsException(String message) {
        super(message, "INSUFFICIENT_FUNDS");
    }
}
