package com.pulsepay.transaction.exception;

/**
 * Exception thrown when an operation is attempted on a transaction that is in an incompatible state.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class InvalidTransactionStateException extends TransactionException {

    /** Constructs an InvalidTransactionStateException with the given message and INVALID_TRANSACTION_STATE error code. */
    public InvalidTransactionStateException(String message) {
        super(message, "INVALID_TRANSACTION_STATE");
    }
}
