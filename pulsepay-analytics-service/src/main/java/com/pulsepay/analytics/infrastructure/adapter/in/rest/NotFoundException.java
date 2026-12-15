package com.pulsepay.analytics.infrastructure.adapter.in.rest;

/**
 * Runtime exception thrown when a requested analytics resource cannot be found in the data store.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public class NotFoundException extends RuntimeException {

    /** Constructs a NotFoundException with the given detail message. */
    public NotFoundException(String message) {
        super(message);
    }

    /** Constructs a NotFoundException with the given detail message and root cause. */
    public NotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
