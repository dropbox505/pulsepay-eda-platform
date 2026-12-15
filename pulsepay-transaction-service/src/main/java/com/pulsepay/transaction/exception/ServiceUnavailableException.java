package com.pulsepay.transaction.exception;

/**
 * Exception thrown when a downstream service such as the Account Service is unavailable or unreachable.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class ServiceUnavailableException extends TransactionException {

    /** Constructs a ServiceUnavailableException with the given message and SERVICE_UNAVAILABLE error code. */
    public ServiceUnavailableException(String message) {
        super(message, "SERVICE_UNAVAILABLE");
    }
}
