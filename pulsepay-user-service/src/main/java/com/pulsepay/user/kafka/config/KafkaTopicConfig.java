package com.pulsepay.user.kafka.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Kafka topic configuration that declares user-event topics and their dead-letter topic counterparts.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class KafkaTopicConfig {

    private static final int PARTITIONS = 2;
    private static final int REPLICAS   = 3;
    private static final int DLT_PARTS  = 1;

    @Value("${spring.kafka.topics.user-events:user.events}")
    private String userEventsTopic;

    /** Declares the user-events topic and its DLT with the configured partition and replica counts. */
    @Bean
    public KafkaAdmin.NewTopics userServiceTopics() {
        return new KafkaAdmin.NewTopics(
            TopicBuilder.name(userEventsTopic).partitions(PARTITIONS).replicas(REPLICAS).build(),
            TopicBuilder.name(userEventsTopic + ".DLT").partitions(DLT_PARTS).replicas(REPLICAS).build()
        );
    }
}
