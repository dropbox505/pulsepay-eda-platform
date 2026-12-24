package com.pulsepay.events.config;

/**
 * Central registry of Kafka topic names used across the PulsePay Banking EDA Platform.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public final class KafkaTopics {

    /** Prevents instantiation of this utility constants class. */
    private KafkaTopics() {
        throw new UnsupportedOperationException("KafkaTopics is a constants class.");
    }
    
    // =========================================================================
    //  USER DOMAIN (7 topics)
    //  Published by: user-service
    // =========================================================================
    public static final String USER_REGISTERED = "pulsepay.user.registered";
    public static final String USER_UPDATED = "pulsepay.user.updated";
    public static final String USER_LOGIN_SUCCESS = "pulsepay.user.login.success";
    public static final String USER_LOGIN_FAILED = "pulsepay.user.login.failed";
    public static final String USER_SUSPICIOUS_ACTIVITY = "pulsepay.user.suspicious.activity";
    public static final String USER_LOGOUT = "pulsepay.user.logout";
    public static final String USER_PASSWORD_RESET_REQUESTED = "pulsepay.user.password.reset.requested";

    /** Temporary compatibility topic for draining pre-migration user events; not used by current producers. */
    public static final String LEGACY_USER_EVENTS = "user.events";

    // =========================================================================
    //  ACCOUNT DOMAIN (5 topics)
    //  Published by: account-service
    // =========================================================================

    /** Published by account-service. Partitions: 3 */
    public static final String ACCOUNT_OPENED = "pulsepay.account.opened";

    /** Published by account-service. Partitions: 3 */
    public static final String ACCOUNT_STATUS_CHANGED = "pulsepay.account.status.changed";

    /** Published by account-service. Partitions: 3 */
    public static final String ACCOUNT_CLOSED = "pulsepay.account.closed";

    /** Published by account-service. Partitions: 3 */
    public static final String ACCOUNT_SUSPENDED = "pulsepay.account.suspended";

    /** Published by account-service. Partitions: 3 */
    public static final String ACCOUNT_BALANCE_UPDATED = "pulsepay.account.balance.updated";
    
    public static final String ACCOUNT_COMPENSATION ="pulsepay.account.compensation";

    // =========================================================================
    //  CUSTOMER DOMAIN (4 topics)
    //  Published by: customer-service
    // =========================================================================

    /** Published by customer-service. Partitions: 3 */
    public static final String CUSTOMER_REGISTERED = "pulsepay.customer.registered";

    /** Published by customer-service. Partitions: 3 */
    public static final String CUSTOMER_PROFILE_UPDATED = "pulsepay.customer.profile.updated";

    /** Published by customer-service. Partitions: 3 */
    public static final String CUSTOMER_LOGIN = "pulsepay.customer.login";

    /** Published by customer-service. Partitions: 3 */
    public static final String CUSTOMER_OTP_SENT = "pulsepay.customer.otp.sent";

    // =========================================================================
    //  KYC DOMAIN (4 topics)
    //  Published by: kyc-service
    // =========================================================================

    /** Published by kyc-service. Partitions: 3 */
    public static final String KYC_INITIATED = "pulsepay.kyc.initiated";

    /** Published by kyc-service. Partitions: 3 */
    public static final String ACCOUNT_KYC_COMPLETED = "pulsepay.account.kyc.completed";

    /** Published by kyc-service. Partitions: 3 */
    public static final String KYC_DOCUMENT_UPLOADED = "pulsepay.kyc.document.uploaded";

    /** Published by kyc-service. Partitions: 3 */
    public static final String KYC_MANUAL_REVIEW_REQUESTED = "pulsepay.kyc.manual.review.requested";

    // =========================================================================
    //  FRAUD DOMAIN (3 topics)
    //  Published by: fraud-service
    // =========================================================================

    /** Published by fraud-service. Partitions: 3 */
    public static final String ACCOUNT_FRAUD_CHECKED = "pulsepay.account.fraud.checked";

    /** Published by fraud-service. Partitions: 3 */
    public static final String FRAUD_ALERT_RAISED = "pulsepay.fraud.alert.raised";

    /** Published by fraud-service. Partitions: 3 */
    public static final String FRAUD_CASE_CREATED = "pulsepay.fraud.case.created";

    // =========================================================================
    //  TRANSACTION DOMAIN (4 topics)
    //  Published by: transaction-service
    //  Higher throughput – 6 partitions each
    // =========================================================================

    /** Published by transaction-service. Partitions: 6 */
    public static final String TRANSACTION_INITIATED = "pulsepay.transaction.initiated";

    /** Published by transaction-service. Partitions: 6 */
    public static final String TRANSACTION_COMPLETED = "pulsepay.transaction.completed";

    /** Published by transaction-service. Partitions: 6 */
    public static final String TRANSACTION_FAILED = "pulsepay.transaction.failed";

    /** Published by transaction-service. Partitions: 6 */
    public static final String TRANSACTION_REVERSED = "pulsepay.transaction.reversed";

    // =========================================================================
    //  NOTIFICATION DOMAIN (3 topics)
    //  Published by: notification-service
    // =========================================================================

    /** Published by any service; consumed by notification-service. Partitions: 3 */
    public static final String NOTIFICATION_REQUESTED = "pulsepay.notification.requested";

    /** Published by notification-service. Partitions: 3 */
    public static final String NOTIFICATION_DELIVERED = "pulsepay.notification.delivered";

    /** Published by notification-service. Partitions: 3 */
    public static final String NOTIFICATION_FAILED = "pulsepay.notification.failed";
    
    public static final String NOTIFICATION_ACCOUNT = "pulsepay.notifications.account";

    // =========================================================================
    //  USER SECURITY EVENTS (published by user-service)
    //  Published by: user-service
    // =========================================================================

    // =========================================================================
    //  SAGA / ORCHESTRATION DOMAIN (2 topics)
    //  Published by: account-opening-saga / orchestrator
    // =========================================================================

    /** Published by saga orchestrator on successful account opening completion. Partitions: 3 */
    public static final String SAGA_ACCOUNT_OPENING_COMPLETED = "pulsepay.saga.account.opening.completed";

    /** Published by saga orchestrator on account opening failure / compensation. Partitions: 3 */
    public static final String SAGA_ACCOUNT_OPENING_FAILED = "pulsepay.saga.account.opening.failed";

    // =========================================================================
    //  DLT Suffix Constant
    // =========================================================================

    /** Suffix appended to a primary topic name to form its dead-letter topic. */
    public static final String DLT_SUFFIX = ".DLT";

    // =========================================================================
    //  DEAD-LETTER TOPICS (1 partition, 30-day retention)
    //  Spring Kafka's DeadLetterPublishingRecoverer appends ".DLT" by convention.
    // =========================================================================

    // Account domain DLTs
    public static final String ACCOUNT_OPENED_DLT                  = ACCOUNT_OPENED + DLT_SUFFIX;
    public static final String ACCOUNT_STATUS_CHANGED_DLT          = ACCOUNT_STATUS_CHANGED + DLT_SUFFIX;
    public static final String ACCOUNT_CLOSED_DLT                  = ACCOUNT_CLOSED + DLT_SUFFIX;
    public static final String ACCOUNT_SUSPENDED_DLT               = ACCOUNT_SUSPENDED + DLT_SUFFIX;
    public static final String ACCOUNT_BALANCE_UPDATED_DLT         = ACCOUNT_BALANCE_UPDATED + DLT_SUFFIX;

    // Customer domain DLTs
    public static final String CUSTOMER_REGISTERED_DLT             = CUSTOMER_REGISTERED + DLT_SUFFIX;
    public static final String CUSTOMER_PROFILE_UPDATED_DLT        = CUSTOMER_PROFILE_UPDATED + DLT_SUFFIX;
    public static final String CUSTOMER_LOGIN_DLT                  = CUSTOMER_LOGIN + DLT_SUFFIX;
    public static final String CUSTOMER_OTP_SENT_DLT               = CUSTOMER_OTP_SENT + DLT_SUFFIX;

    // KYC domain DLTs
    public static final String KYC_INITIATED_DLT                   = KYC_INITIATED + DLT_SUFFIX;
    public static final String ACCOUNT_KYC_COMPLETED_DLT           = ACCOUNT_KYC_COMPLETED + DLT_SUFFIX;
    public static final String KYC_DOCUMENT_UPLOADED_DLT           = KYC_DOCUMENT_UPLOADED + DLT_SUFFIX;
    public static final String KYC_MANUAL_REVIEW_REQUESTED_DLT     = KYC_MANUAL_REVIEW_REQUESTED + DLT_SUFFIX;

    // Fraud domain DLTs
    public static final String ACCOUNT_FRAUD_CHECKED_DLT           = ACCOUNT_FRAUD_CHECKED + DLT_SUFFIX;
    public static final String FRAUD_ALERT_RAISED_DLT              = FRAUD_ALERT_RAISED + DLT_SUFFIX;
    public static final String FRAUD_CASE_CREATED_DLT              = FRAUD_CASE_CREATED + DLT_SUFFIX;

    // Transaction domain DLTs
    public static final String TRANSACTION_INITIATED_DLT           = TRANSACTION_INITIATED + DLT_SUFFIX;
    public static final String TRANSACTION_COMPLETED_DLT           = TRANSACTION_COMPLETED + DLT_SUFFIX;
    public static final String TRANSACTION_FAILED_DLT              = TRANSACTION_FAILED + DLT_SUFFIX;
    public static final String TRANSACTION_REVERSED_DLT            = TRANSACTION_REVERSED + DLT_SUFFIX;

    // Notification domain DLTs
    public static final String NOTIFICATION_REQUESTED_DLT          = NOTIFICATION_REQUESTED + DLT_SUFFIX;
    public static final String NOTIFICATION_DELIVERED_DLT          = NOTIFICATION_DELIVERED + DLT_SUFFIX;
    public static final String NOTIFICATION_FAILED_DLT             = NOTIFICATION_FAILED + DLT_SUFFIX;

    // User domain DLTs
    public static final String USER_REGISTERED_DLT                  = USER_REGISTERED + DLT_SUFFIX;
    public static final String USER_UPDATED_DLT                     = USER_UPDATED + DLT_SUFFIX;
    public static final String USER_LOGIN_SUCCESS_DLT               = USER_LOGIN_SUCCESS + DLT_SUFFIX;
    public static final String USER_LOGIN_FAILED_DLT                = USER_LOGIN_FAILED + DLT_SUFFIX;
    public static final String USER_SUSPICIOUS_ACTIVITY_DLT         = USER_SUSPICIOUS_ACTIVITY + DLT_SUFFIX;
    public static final String USER_LOGOUT_DLT                      = USER_LOGOUT + DLT_SUFFIX;
    public static final String USER_PASSWORD_RESET_REQUESTED_DLT    = USER_PASSWORD_RESET_REQUESTED + DLT_SUFFIX;
    public static final String LEGACY_USER_EVENTS_DLT                = LEGACY_USER_EVENTS + DLT_SUFFIX;

    // Saga domain DLTs
    public static final String SAGA_ACCOUNT_OPENING_COMPLETED_DLT  = SAGA_ACCOUNT_OPENING_COMPLETED + DLT_SUFFIX;
    public static final String SAGA_ACCOUNT_OPENING_FAILED_DLT     = SAGA_ACCOUNT_OPENING_FAILED + DLT_SUFFIX;

    // =========================================================================
    //  Helper
    // =========================================================================

    /** Returns the dead-letter topic name for the given primary Kafka topic by appending the DLT suffix. */
    public static String dlt(String primaryTopic) {
        return primaryTopic + DLT_SUFFIX;
    }
}
