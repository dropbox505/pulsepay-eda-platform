package com.pulsepay.account.domain.exception;

/**
 * Runtime exception thrown when a customer record cannot be located in the data store.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class CustomerNotFoundException extends RuntimeException {

    /** Constructs an exception with a custom message. */
    public CustomerNotFoundException(String message) {
        super(message);
    }

    /** Constructs an exception identifying the field and value that produced the miss. */
    public CustomerNotFoundException(String field, String value) {
        super("Customer not found with " + field + ": " + value);
    }
}
