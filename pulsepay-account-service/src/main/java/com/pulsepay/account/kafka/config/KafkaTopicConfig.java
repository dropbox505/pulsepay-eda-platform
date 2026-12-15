package com.pulsepay.account.kafka.config;

import com.pulsepay.events.config.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Kafka topic provisioning configuration that declares all account service topics and their DLT counterparts.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class KafkaTopicConfig {

    private static final int STD = 3;
    private static final int DLT = 1;
    private static final int RF  = 3;

    /** Declares all account service Kafka topics and their dead-letter counterparts for automatic creation. */
    @Bean
    public KafkaAdmin.NewTopics accountServiceTopics() {
        return new KafkaAdmin.NewTopics(
            // Account domain — owned by this service
            t(KafkaTopics.ACCOUNT_OPENED, STD),
            t(KafkaTopics.ACCOUNT_STATUS_CHANGED, STD),
            t(KafkaTopics.ACCOUNT_CLOSED, STD),
            t(KafkaTopics.ACCOUNT_SUSPENDED, STD),
            t(KafkaTopics.ACCOUNT_BALANCE_UPDATED, STD),
            // Routing topics published by account-service to trigger downstream flows
//            t("banking.kyc.initiation", STD),
//            t("banking.fraud.check", STD),
//            t("banking.notifications.account", STD),
//            t("pulsepay.account.compensation", STD),
            
            t(KafkaTopics.KYC_INITIATED, STD),
            t(KafkaTopics.ACCOUNT_FRAUD_CHECKED, STD),
            t(KafkaTopics.NOTIFICATION_ACCOUNT, STD),
            t(KafkaTopics.ACCOUNT_COMPENSATION, STD),
            
            t(KafkaTopics.CUSTOMER_LOGIN, STD),
            t(KafkaTopics.ACCOUNT_KYC_COMPLETED, STD),
            t(KafkaTopics.ACCOUNT_FRAUD_CHECKED, STD),
            t(KafkaTopics.SAGA_ACCOUNT_OPENING_COMPLETED, STD),
            t(KafkaTopics.SAGA_ACCOUNT_OPENING_FAILED, STD),
            // Dead Letter Topics
            d(KafkaTopics.ACCOUNT_OPENED_DLT),
            d(KafkaTopics.ACCOUNT_STATUS_CHANGED_DLT),
            d(KafkaTopics.ACCOUNT_CLOSED_DLT),
            d(KafkaTopics.ACCOUNT_SUSPENDED_DLT),
            d(KafkaTopics.ACCOUNT_BALANCE_UPDATED_DLT),
            d(KafkaTopics.CUSTOMER_LOGIN_DLT),
            d(KafkaTopics.ACCOUNT_KYC_COMPLETED_DLT),
            d(KafkaTopics.ACCOUNT_FRAUD_CHECKED_DLT),
            d(KafkaTopics.SAGA_ACCOUNT_OPENING_COMPLETED_DLT),
            d(KafkaTopics.SAGA_ACCOUNT_OPENING_FAILED_DLT),
            d("banking.kyc.initiation.DLT"),
            d("banking.fraud.check.DLT"),
            d("banking.notifications.account.DLT"),
            d("pulsepay.account.compensation.DLT")
        );
    }

    /** Creates a standard Kafka topic with the given name, partition count, and default replication factor. */
    private NewTopic t(String name, int partitions) {
        return TopicBuilder.name(name).partitions(partitions).replicas(RF).build();
    }

    /** Creates a dead-letter topic (DLT) with 1 partition and default replication factor. */
    private NewTopic d(String name) {
        return TopicBuilder.name(name).partitions(DLT).replicas(RF).build();
    }
}
