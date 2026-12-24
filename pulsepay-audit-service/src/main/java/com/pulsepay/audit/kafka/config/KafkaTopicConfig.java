package com.pulsepay.audit.kafka.config;

import org.springframework.context.annotation.Configuration;

/**
 * Kafka topic configuration placeholder for the audit service.
 *
 * The audit service consumes topics owned by their respective producer services.
 * It does not auto-create or declare those primary topics or their DLT topics.
 */
@Configuration
public class KafkaTopicConfig {
}
