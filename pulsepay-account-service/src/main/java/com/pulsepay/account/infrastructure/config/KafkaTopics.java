package com.pulsepay.account.infrastructure.config;

/**
 * Central registry of Kafka topic name constants used across the account service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public final class KafkaTopics {

    /** Prevents instantiation of this utility constant class. */
    private KafkaTopics() {}

    public static final String ACCOUNT_OPENED = "pulsepay.account.opened";
    public static final String ACCOUNT_STATUS_CHANGED = "pulsepay.account.status.changed";
    public static final String ACCOUNT_KYC_COMPLETED = "pulsepay.account.kyc.completed";
    public static final String ACCOUNT_FRAUD_CHECKED = "pulsepay.account.fraud.checked";
    public static final String ACCOUNT_COMPENSATION = "pulsepay.account.compensation";
    public static final String KYC_INITIATION = "banking.kyc.initiation";
    public static final String FRAUD_CHECK = "banking.fraud.check";
    public static final String NOTIFICATIONS_ACCOUNT = "banking.notifications.account";
    public static final String ACCOUNT_DLT = "pulsepay.account.opened.DLT";

    // Customer lifecycle topics
    public static final String CUSTOMER_REGISTERED = "pulsepay.customer.registered";
    public static final String CUSTOMER_LOGIN = "pulsepay.customer.login";

    // Account lifecycle topics
    public static final String ACCOUNT_CLOSED = "pulsepay.account.closed";
    public static final String ACCOUNT_SUSPENDED = "pulsepay.account.suspended";

    // Saga topics
    public static final String SAGA_ACCOUNT_OPENING_COMPLETED = "pulsepay.saga.account.opening.completed";
    public static final String SAGA_ACCOUNT_OPENING_FAILED = "pulsepay.saga.account.opening.failed";
}
