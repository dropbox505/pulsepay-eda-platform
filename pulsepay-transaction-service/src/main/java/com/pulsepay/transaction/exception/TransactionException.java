package com.pulsepay.transaction.exception;

/**
 * Base runtime exception for all transaction-related errors, carrying an error code for programmatic handling.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class TransactionException extends RuntimeException {

    private final String errorCode;

    /** Constructs a TransactionException with a message and a specific error code. */
    public TransactionException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    /** Constructs a TransactionException with a message and the default error code TRANSACTION_ERROR. */
    public TransactionException(String message) {
        super(message);
        this.errorCode = "TRANSACTION_ERROR";
    }

    /** Returns the error code associated with this transaction exception. */
    public String getErrorCode() {
        return errorCode;
    }
}
