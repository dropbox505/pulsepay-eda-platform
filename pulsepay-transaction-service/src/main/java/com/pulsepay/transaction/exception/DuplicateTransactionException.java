package com.pulsepay.transaction.exception;

/**
 * Exception thrown when a transaction with the same idempotency key has already been submitted.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class DuplicateTransactionException extends TransactionException {

    /** Constructs a DuplicateTransactionException with the given message and DUPLICATE_TRANSACTION error code. */
    public DuplicateTransactionException(String message) {
        super(message, "DUPLICATE_TRANSACTION");
    }
}
