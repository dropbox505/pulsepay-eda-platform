package com.pulsepay.account.constants;

public final class CacheConstants {
    public static final String ACCOUNT_CACHE_PREFIX = "account:";
    public static final String EVENT_PROCESSED_PREFIX = "event:processed:";
    public static final long ACCOUNT_CACHE_TTL_SECONDS = 3600L;
    public static final long EVENT_IDEMPOTENCY_TTL_SECONDS = 86400L;

    private CacheConstants() {
    }
}
