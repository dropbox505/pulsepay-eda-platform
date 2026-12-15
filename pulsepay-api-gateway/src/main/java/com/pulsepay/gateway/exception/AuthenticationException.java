package com.pulsepay.gateway.exception;

/**
 * Runtime exception thrown when JWT authentication fails at the API Gateway level.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class AuthenticationException extends RuntimeException {

    /** Constructs an AuthenticationException with the specified failure message. */
    public AuthenticationException(String message) {
        super(message);
    }
}
