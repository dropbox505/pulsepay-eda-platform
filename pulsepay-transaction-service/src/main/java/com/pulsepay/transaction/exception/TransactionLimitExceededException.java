package com.pulsepay.transaction.exception;

/**
 * Exception thrown when a transaction amount or frequency exceeds the configured account or regulatory limits.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class TransactionLimitExceededException extends TransactionException {

    /** Constructs a TransactionLimitExceededException with the given message and TRANSACTION_LIMIT_EXCEEDED error code. */
    public TransactionLimitExceededException(String message) {
        super(message, "TRANSACTION_LIMIT_EXCEEDED");
    }
}
