package com.pulsepay.notification.infrastructure.config;

import com.pulsepay.events.config.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Configuration class that declares and auto-provisions Kafka topics owned by the Notification Service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class KafkaTopicConfig {

    private static final int STD = 3;
    private static final int DLT = 1;
    private static final int RF  = 3;

    /** Declares all standard and dead-letter notification topics with configured partitions and replication factor. */
    @Bean
    public KafkaAdmin.NewTopics notificationServiceTopics() {
        return new KafkaAdmin.NewTopics(
            // Notification domain — owned by this service
            t(KafkaTopics.NOTIFICATION_REQUESTED, STD),
            t(KafkaTopics.NOTIFICATION_DELIVERED, STD),
            t(KafkaTopics.NOTIFICATION_FAILED, STD),
            // Dead Letter Topics
            d(KafkaTopics.NOTIFICATION_REQUESTED_DLT),
            d(KafkaTopics.NOTIFICATION_DELIVERED_DLT),
            d(KafkaTopics.NOTIFICATION_FAILED_DLT)
        );
    }

    /** Creates a standard topic with the given name and partition count using the default replication factor. */
    private NewTopic t(String name, int partitions) {
        return TopicBuilder.name(name).partitions(partitions).replicas(RF).build();
    }

    /** Creates a single-partition dead-letter topic with the given name and default replication factor. */
    private NewTopic d(String name) {
        return TopicBuilder.name(name).partitions(DLT).replicas(RF).build();
    }
}
