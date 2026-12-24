package com.pulsepay.user.constants;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = DltRetryConstants.PROPERTIES_PREFIX)
public class KafkaDltRetryProperties {
    private boolean enabled = DltRetryConstants.DEFAULT_ENABLED;
    private long fixedDelayMs = DltRetryConstants.DEFAULT_FIXED_DELAY_MS;
    private int batchSize = DltRetryConstants.DEFAULT_BATCH_SIZE;
    private int maxRetries = DltRetryConstants.DEFAULT_MAX_RETRIES;
    private long initialDelayMs = DltRetryConstants.DEFAULT_INITIAL_DELAY_MS;
    private double backoffMultiplier = DltRetryConstants.DEFAULT_BACKOFF_MULTIPLIER;
    private long maxBackoffMs = DltRetryConstants.DEFAULT_MAX_BACKOFF_MS;
    private long producerAckTimeoutMs = DltRetryConstants.DEFAULT_PRODUCER_ACK_TIMEOUT_MS;
}
