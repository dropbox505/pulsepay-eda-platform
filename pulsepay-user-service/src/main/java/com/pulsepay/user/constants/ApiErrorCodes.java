package com.pulsepay.user.constants;

public final class ApiErrorCodes {
    public static final String VALIDATION_ERROR = "VALIDATION_ERROR";
    public static final String USER_ALREADY_EXISTS = "USER_ALREADY_EXISTS";
    public static final String USER_NOT_FOUND = "USER_NOT_FOUND";
    public static final String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String OTP_ERROR = "OTP_ERROR";
    public static final String RATE_LIMIT_EXCEEDED = "RATE_LIMIT_EXCEEDED";
    public static final String INVALID_TOKEN = "INVALID_TOKEN";
    public static final String TWILIO_ERROR = "TWILIO_ERROR";
    public static final String EMAIL_DELIVERY_FAILED = "EMAIL_DELIVERY_FAILED";
    public static final String TOKEN_EXPIRED = "TOKEN_EXPIRED";
    public static final String UNAUTHENTICATED = "UNAUTHENTICATED";
    public static final String FORBIDDEN = "FORBIDDEN";
    public static final String BAD_REQUEST = "BAD_REQUEST";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    private ApiErrorCodes() {
    }
}
