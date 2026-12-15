package com.pulsepay.account.domain.exception;

/**
 * Runtime exception thrown when an attempt is made to create a bank account that already exists.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class DuplicateAccountException extends RuntimeException {

    /** Constructs an exception with a custom message. */
    public DuplicateAccountException(String message) {
        super(message);
    }

    /** Constructs an exception identifying the duplicate field and its conflicting value. */
    public DuplicateAccountException(String field, String value) {
        super("Account already exists with " + field + ": " + value);
    }
}
