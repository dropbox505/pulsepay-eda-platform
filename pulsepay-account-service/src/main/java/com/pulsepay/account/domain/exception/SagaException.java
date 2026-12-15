package com.pulsepay.account.domain.exception;

/**
 * Runtime exception thrown when an invalid state transition or unrecoverable error occurs within a saga.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class SagaException extends RuntimeException {

    /** Constructs a saga exception with a descriptive message. */
    public SagaException(String message) {
        super(message);
    }

    /** Constructs a saga exception with a descriptive message and an underlying cause. */
    public SagaException(String message, Throwable cause) {
        super(message, cause);
    }
}
