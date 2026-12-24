package com.pulsepay.user.constants;

public final class DltRetryConstants {
    public static final String PROPERTIES_PREFIX = "kafka.dlt.retry";
    public static final String FIXED_DELAY_PROPERTY = "kafka.dlt.retry.fixed-delay-ms";

    public static final boolean DEFAULT_ENABLED = true;
    public static final long DEFAULT_FIXED_DELAY_MS = 30_000L;
    public static final int DEFAULT_BATCH_SIZE = 50;
    public static final int DEFAULT_MAX_RETRIES = 5;
    public static final long DEFAULT_INITIAL_DELAY_MS = 30_000L;
    public static final double DEFAULT_BACKOFF_MULTIPLIER = 2.0;
    public static final long DEFAULT_MAX_BACKOFF_MS = 3_600_000L;
    public static final long DEFAULT_PRODUCER_ACK_TIMEOUT_MS = 30_000L;
    

    private DltRetryConstants() {
    }
}
