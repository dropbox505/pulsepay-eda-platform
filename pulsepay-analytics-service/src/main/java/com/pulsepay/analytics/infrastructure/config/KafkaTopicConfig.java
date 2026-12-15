package com.pulsepay.analytics.infrastructure.config;

import org.springframework.context.annotation.Configuration;

/**
 * Kafka topic configuration placeholder; the analytics service is a pure consumer and declares no topics of its own.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
// analytics-service is a pure consumer — it owns no topics and publishes no events.
// Topics it consumes are declared by their respective producer services.
@Configuration
public class KafkaTopicConfig {
}
