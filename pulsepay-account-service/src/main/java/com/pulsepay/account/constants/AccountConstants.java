package com.pulsepay.account.constants;

public final class AccountConstants {
    public static final String DEFAULT_CURRENCY = "USD";
    public static final String ACCOUNT_NUMBER_PREFIX = "ACC";
    public static final int ACCOUNT_NUMBER_DIGITS = 10;

    public static final int MAX_RETRY_ATTEMPTS = 3;
    public static final int OUTBOX_MAX_RETRY_COUNT = 3;

    private AccountConstants() {
    }
}
