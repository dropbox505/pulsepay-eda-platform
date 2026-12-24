package com.pulsepay.user.kafka.config;

import com.pulsepay.events.config.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Declares user-service event topics and their dead-letter counterparts.
 */
@Configuration
public class KafkaTopicConfig {

    private static final int PARTITIONS = 3;
    private static final int DLT_PARTITIONS = 1;
    private static final int REPLICAS = 3;

    /** Declares user event topics for creation by KafkaAdmin during application startup. */
    @Bean
    public KafkaAdmin.NewTopics userServiceTopics() {
        return new KafkaAdmin.NewTopics(
                topic(KafkaTopics.USER_REGISTERED, PARTITIONS),
                topic(KafkaTopics.USER_UPDATED, PARTITIONS),
                topic(KafkaTopics.USER_LOGIN_SUCCESS, PARTITIONS),
                topic(KafkaTopics.USER_LOGIN_FAILED, PARTITIONS),
                topic(KafkaTopics.USER_SUSPICIOUS_ACTIVITY, PARTITIONS),
                topic(KafkaTopics.USER_LOGOUT, PARTITIONS),
                topic(KafkaTopics.USER_PASSWORD_RESET_REQUESTED, PARTITIONS),
                topic(KafkaTopics.USER_REGISTERED_DLT, DLT_PARTITIONS),
                topic(KafkaTopics.USER_UPDATED_DLT, DLT_PARTITIONS),
                topic(KafkaTopics.USER_LOGIN_SUCCESS_DLT, DLT_PARTITIONS),
                topic(KafkaTopics.USER_LOGIN_FAILED_DLT, DLT_PARTITIONS),
                topic(KafkaTopics.USER_SUSPICIOUS_ACTIVITY_DLT, DLT_PARTITIONS),
                topic(KafkaTopics.USER_LOGOUT_DLT, DLT_PARTITIONS),
                topic(KafkaTopics.USER_PASSWORD_RESET_REQUESTED_DLT, DLT_PARTITIONS)
        );
    }

    private NewTopic topic(String name, int partitions) {
        return TopicBuilder.name(name).partitions(partitions).replicas(REPLICAS).build();
    }
}
