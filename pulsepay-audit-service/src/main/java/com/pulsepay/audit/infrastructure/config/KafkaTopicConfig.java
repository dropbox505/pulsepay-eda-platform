package com.pulsepay.audit.infrastructure.config;

import org.springframework.context.annotation.Configuration;

/**
 * Kafka topic configuration placeholder; the audit service is a pure consumer and declares no owned topics.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
// audit-service is a pure consumer — it owns no topics and publishes no events.
// Topics it consumes are declared by their respective producer services.
@Configuration
public class KafkaTopicConfig {
}
