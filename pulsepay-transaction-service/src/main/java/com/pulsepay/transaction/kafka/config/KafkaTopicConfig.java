package com.pulsepay.transaction.kafka.config;

import com.pulsepay.events.config.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Kafka topic configuration that declares all transaction service topics with appropriate partitions and replication factors.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class KafkaTopicConfig {

    private static final int TXN = 6;
    private static final int STD = 3;
    private static final int DLT = 1;
    private static final int RF  = 3;

    /** Creates all transaction domain and DLT Kafka topics with configured partition counts and replication. */
    @Bean
    public KafkaAdmin.NewTopics transactionServiceTopics() {
        return new KafkaAdmin.NewTopics(
            // Transaction domain — owned by this service (high-throughput, TXN partitions)
            t(KafkaTopics.TRANSACTION_INITIATED, TXN),
            t(KafkaTopics.TRANSACTION_COMPLETED, TXN),
            t(KafkaTopics.TRANSACTION_FAILED, TXN),
            t(KafkaTopics.TRANSACTION_REVERSED, TXN),
            // Fraud result reply topic (transaction-service receives fraud check results)
            t("pulsepay.fraud.result", STD),
            // Dead Letter Topics
            d(KafkaTopics.TRANSACTION_INITIATED_DLT),
            d(KafkaTopics.TRANSACTION_COMPLETED_DLT),
            d(KafkaTopics.TRANSACTION_FAILED_DLT),
            d(KafkaTopics.TRANSACTION_REVERSED_DLT),
            d("pulsepay.fraud.result.DLT")
        );
    }

    /** Builds a standard Kafka topic with the given name and partition count using the default replication factor. */
    private NewTopic t(String name, int partitions) {
        return TopicBuilder.name(name).partitions(partitions).replicas(RF).build();
    }

    /** Builds a Dead Letter Topic with a single partition and the default replication factor. */
    private NewTopic d(String name) {
        return TopicBuilder.name(name).partitions(DLT).replicas(RF).build();
    }
}
