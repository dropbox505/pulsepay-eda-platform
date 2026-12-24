package com.pulsepay.account.constants;

public final class ApiMessages {
    public static final String DATA_INTEGRITY_VIOLATION =
            "A customer or account value already exists.";
    public static final String VALIDATION_FAILED_PREFIX = "Validation failed: ";
    public static final String CONSTRAINT_VIOLATION_PREFIX = "Constraint violation: ";
    public static final String ACCESS_DENIED = "Access denied: insufficient permissions";
    public static final String UNEXPECTED_ERROR =
            "An unexpected error occurred. Please try again later.";
    public static final String FRAUD_EVENT_PROCESSING_FAILED =
            "Failed to process fraud checked event";
    public static final String KYC_EVENT_PROCESSING_FAILED =
            "Failed to process KYC completed event";
    public static final String EVENT_PUBLISH_FAILED =
            "Failed to publish event to Kafka";
    public static final String ACCOUNT_OPENED_EVENT_PUBLISH_FAILED =
            "Failed to publish AccountOpenedEvent";
    public static final String CACHE_ACCOUNT_MARKER = "1";

    private ApiMessages() {
    }
}
