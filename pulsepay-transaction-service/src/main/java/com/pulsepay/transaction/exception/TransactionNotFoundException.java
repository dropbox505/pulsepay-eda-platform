package com.pulsepay.transaction.exception;

/**
 * Exception thrown when a requested transaction cannot be found by ID or reference number.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class TransactionNotFoundException extends TransactionException {

    /** Constructs a TransactionNotFoundException with the given message and TRANSACTION_NOT_FOUND error code. */
    public TransactionNotFoundException(String message) {
        super(message, "TRANSACTION_NOT_FOUND");
    }
}
