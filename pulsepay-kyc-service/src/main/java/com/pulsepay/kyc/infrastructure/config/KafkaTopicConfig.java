package com.pulsepay.kyc.infrastructure.config;

import com.pulsepay.events.config.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Kafka topic configuration declaring all KYC service topics and their corresponding dead-letter topics.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class KafkaTopicConfig {

    private static final int STD = 3;
    private static final int DLT = 1;
    private static final int RF  = 3;

    /** Declares all KYC domain topics and their DLTs as a single KafkaAdmin.NewTopics bean. */
    @Bean
    public KafkaAdmin.NewTopics kycServiceTopics() {
        return new KafkaAdmin.NewTopics(
            // KYC domain — owned by this service
            t(KafkaTopics.KYC_INITIATED, STD),
            t(KafkaTopics.ACCOUNT_KYC_COMPLETED, STD),
            t(KafkaTopics.KYC_DOCUMENT_UPLOADED, STD),
            t(KafkaTopics.KYC_MANUAL_REVIEW_REQUESTED, STD),
            // Dead Letter Topics
            d(KafkaTopics.KYC_INITIATED_DLT),
            d(KafkaTopics.ACCOUNT_KYC_COMPLETED_DLT),
            d(KafkaTopics.KYC_DOCUMENT_UPLOADED_DLT),
            d(KafkaTopics.KYC_MANUAL_REVIEW_REQUESTED_DLT),
            // DLT-of-DLT: kyc-service error handler publishes here when it fails
            // to process a message from pulsepay.account.opened.DLT
            d("pulsepay.account.opened.DLT.DLT")
        );
    }

    /** Builds a standard NewTopic with the given name, partition count, and default replication factor. */
    private NewTopic t(String name, int partitions) {
        return TopicBuilder.name(name).partitions(partitions).replicas(RF).build();
    }

    /** Builds a dead-letter NewTopic with a single partition and default replication factor. */
    private NewTopic d(String name) {
        return TopicBuilder.name(name).partitions(DLT).replicas(RF).build();
    }
}
