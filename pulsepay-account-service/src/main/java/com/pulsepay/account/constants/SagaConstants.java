package com.pulsepay.account.constants;

public final class SagaConstants {
    public static final double FRAUD_SCORE_THRESHOLD = 0.7;
    public static final long SAGA_DEADLINE_MINUTES = 30L;
    public static final int MAX_RECOVERY_ATTEMPTS = 5;
    public static final int INITIAL_RETRY_COUNT = 0;
    public static final int EVENT_VERSION = 1;
    public static final long TOTAL_DURATION_MS_ZERO = 0L;

    public static final String NO_SAGA_FOUND_PREFIX = "No saga found for accountId: ";
    public static final String KYC_REJECTED_PREFIX = "KYC rejected: ";
    public static final String FRAUD_DETECTED_PREFIX = "Fraud detected with score: ";
    public static final String TERMINAL_STATE_PREFIX = "Saga is already in terminal state: ";
    public static final String INVALID_TRANSITION_PREFIX = "Invalid saga transition from ";
    public static final String INVALID_TRANSITION_ACCOUNT_PREFIX = " for account ";
    public static final String INVALID_TRANSITION_EXPECTED_PREFIX = "; expected ";
    public static final String DEADLINE_EXCEEDED = "Saga deadline exceeded";
    public static final String DEADLINE_EXCEEDED_WITH_ID_PREFIX = "Saga deadline exceeded: ";

    private SagaConstants() {
    }
}
