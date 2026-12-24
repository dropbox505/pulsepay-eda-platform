package com.pulsepay.account.constants;

public final class KafkaEventConstants {
    public static final String ACCOUNT_OPENED = "ACCOUNT_OPENED";
    public static final String ACCOUNT_ACTIVATED = "ACCOUNT_ACTIVATED";
    public static final String ACCOUNT_OPENING_CANCELLED = "ACCOUNT_OPENING_CANCELLED";
    public static final String SAGA_ACCOUNT_OPENING_COMPLETED = "SAGA_ACCOUNT_OPENING_COMPLETED";
    public static final String SAGA_ACCOUNT_OPENING_FAILED = "SAGA_ACCOUNT_OPENING_FAILED";

    public static final String ACCOUNT_ID_FIELD = "accountId";
    public static final String EVENT_TYPE_FIELD = "eventType";
    public static final String TIMESTAMP_FIELD = "timestamp";
    public static final String REASON_FIELD = "reason";
    public static final String FAILED_AT_FIELD = "failedAt";
    public static final String UNKNOWN = "UNKNOWN";
    public static final String APPROVED = "APPROVED";
    public static final String CLEARED = "CLEARED";
    public static final String COMPLETED = "COMPLETED";

    public static final String KYC_CONSUMER = "account-kyc-consumer";
    public static final String SAGA_ID_PREFIX = "SAGA-";
    public static final String PULSEPAY_ACCOUNT_TOPIC_PREFIX = "pulsepay.account.";
    public static final String LEGACY_BANKING_TOPIC_PREFIX = "banking.";

    private KafkaEventConstants() {
    }
}
