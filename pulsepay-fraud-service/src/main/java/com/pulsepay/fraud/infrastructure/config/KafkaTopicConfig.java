package com.pulsepay.fraud.infrastructure.config;

import com.pulsepay.events.config.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Kafka topic configuration class that declares all fraud service topics and their dead letter counterparts.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class KafkaTopicConfig {

    private static final int STD = 3;
    private static final int DLT = 1;
    private static final int RF  = 3;

    /** Declares all fraud-domain Kafka topics including standard, DLT, and DLT-of-DLT topics. */
    @Bean
    public KafkaAdmin.NewTopics fraudServiceTopics() {
        return new KafkaAdmin.NewTopics(
            // Fraud domain — owned by this service
            t(KafkaTopics.ACCOUNT_FRAUD_CHECKED, STD),
            t(KafkaTopics.FRAUD_ALERT_RAISED, STD),
            t(KafkaTopics.FRAUD_CASE_CREATED, STD),
            // Dead Letter Topics
            d(KafkaTopics.ACCOUNT_FRAUD_CHECKED_DLT),
            d(KafkaTopics.FRAUD_ALERT_RAISED_DLT),
            d(KafkaTopics.FRAUD_CASE_CREATED_DLT),
            // DLT-of-DLT: fraud-service error handler publishes here when it fails
            // to process a message from pulsepay.account.opened.DLT
            d("pulsepay.account.opened.DLT.DLT")
        );
    }

    /** Builds a standard Kafka topic with the given name, partition count, and replication factor. */
    private NewTopic t(String name, int partitions) {
        return TopicBuilder.name(name).partitions(partitions).replicas(RF).build();
    }

    /** Builds a single-partition Dead Letter Topic with the given name and default replication factor. */
    private NewTopic d(String name) {
        return TopicBuilder.name(name).partitions(DLT).replicas(RF).build();
    }
}
