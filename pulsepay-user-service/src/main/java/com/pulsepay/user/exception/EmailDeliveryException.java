package com.pulsepay.user.exception;

public class EmailDeliveryException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public EmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
