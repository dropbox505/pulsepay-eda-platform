package com.pulsepay.audit.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.pulsepay.audit.infrastructure.adapter.in.messaging.event.AccountOpenedEvent;
import com.pulsepay.audit.infrastructure.adapter.in.messaging.event.FraudCheckedEvent;
import com.pulsepay.audit.infrastructure.adapter.in.messaging.event.KycCompletedEvent;
import com.pulsepay.audit.infrastructure.adapter.in.messaging.event.NotificationRequestedEvent;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.ExponentialBackOff;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Kafka infrastructure configuration providing consumer factories, listener container factories, error handlers, and a producer for dead-letter publishing.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@EnableKafka
@Configuration
public class KafkaConsumerConfig {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.application.name:pulsepay-audit-service}")
    private String applicationName;

    @Value("${spring.kafka.consumer.group-id:audit-service-group}")
    private String groupId;

    @Value("${spring.kafka.properties.security.protocol:}")
    private String securityProtocol;

    @Value("${spring.kafka.properties.sasl.mechanism:}")
    private String saslMechanism;

    @Value("${spring.kafka.sasl.username:}")
    private String saslUsername;

    @Value("${spring.kafka.sasl.password:}")
    private String saslPassword;

    @Value("${spring.kafka.properties.sasl.jaas.config:}")
    private String saslJaasConfigFallback;

    @Value("${spring.kafka.admin.fail-fast:false}")
    private boolean adminFailFast;

    @Value("${spring.kafka.producer.max-block-ms:30000}")
    private int producerMaxBlockMs;

    @Value("${spring.kafka.producer.request-timeout-ms:30000}")
    private int producerRequestTimeoutMs;

    @Value("${spring.kafka.producer.delivery-timeout-ms:120000}")
    private int producerDeliveryTimeoutMs;

    /** Builds SASL/SSL security properties from application configuration; returns an empty map when no protocol is configured. */
    private Map<String, Object> buildSecurityProps() {
        Map<String, Object> props = new HashMap<>();
        if (securityProtocol == null || securityProtocol.isBlank()) return props;
        props.put("security.protocol", securityProtocol);
        props.put("sasl.mechanism", saslMechanism);
        if (!saslUsername.isBlank()) {
            props.put("sasl.jaas.config", String.format(
                    "org.apache.kafka.common.security.plain.PlainLoginModule required username=\"%s\" password=\"%s\";",
                    saslUsername, saslPassword));
        } else if (!saslJaasConfigFallback.isBlank()) {
            props.put("sasl.jaas.config", saslJaasConfigFallback);
        }
        props.put("ssl.endpoint.identification.algorithm", "https");
        props.put("ssl.enabled.protocols", "TLSv1.2,TLSv1.3");
        props.put("reconnect.backoff.ms", 1000);
        props.put("reconnect.backoff.max.ms", 10000);
        props.put("connections.max.idle.ms", 540000);
        props.put("metadata.max.age.ms", 300000);
        props.put("socket.keepalive.enable", true);
        return props;
    }

    // =========================================================================
    // Producer
    // =========================================================================

    /** Creates an idempotent Kafka producer factory used exclusively by the dead-letter publisher. */
    @Bean
    public ProducerFactory<String, Object> producerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.CLIENT_ID_CONFIG, applicationName + "-producer");
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        props.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, producerMaxBlockMs);
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, producerRequestTimeoutMs);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, producerDeliveryTimeoutMs);
        props.putAll(buildSecurityProps());
        log.info("[Kafka] Audit producer configured — brokers={}", bootstrapServers);
        return new DefaultKafkaProducerFactory<>(props);
    }

    /** Creates a KafkaTemplate with observation enabled, used by the dead-letter publishing recoverer. */
    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> producerFactory) {
        KafkaTemplate<String, Object> template = new KafkaTemplate<>(producerFactory);
        template.setObservationEnabled(true);
        return template;
    }

    // =========================================================================
    // Admin
    // =========================================================================

    /** Registers a KafkaAdmin bean for topic introspection; configured to not fail fast when the broker is unavailable. */
    @Bean
    public KafkaAdmin kafkaAdmin() {
        Map<String, Object> props = new HashMap<>();
        props.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(AdminClientConfig.CLIENT_ID_CONFIG, applicationName + "-admin");
        props.put(AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, 30000);
        props.put(AdminClientConfig.RETRIES_CONFIG, 5);
        props.putAll(buildSecurityProps());
        KafkaAdmin admin = new KafkaAdmin(props);
        admin.setFatalIfBrokerNotAvailable(adminFailFast);
        return admin;
    }

    // =========================================================================
    // Shared consumer properties
    // =========================================================================

    /** Returns the shared Kafka consumer properties applied to all consumer factories in this service. */
    private Map<String, Object> commonConsumerProperties() {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.CLIENT_ID_CONFIG, applicationName + "-consumer");
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        props.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 100);
        props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 45000);
        props.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, 15000);
        props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, 300000);
        props.putAll(buildSecurityProps());
        return props;
    }

    // =========================================================================
    // Typed consumer factories
    // =========================================================================

    /** Creates a typed consumer factory that deserializes Kafka messages to {@link AccountOpenedEvent}. */
    @Bean
    public ConsumerFactory<String, AccountOpenedEvent> accountOpenedConsumerFactory() {
        return new DefaultKafkaConsumerFactory<>(
                commonConsumerProperties(), new StringDeserializer(), jsonDeserializer(AccountOpenedEvent.class));
    }

    /** Creates a typed consumer factory that deserializes Kafka messages to {@link KycCompletedEvent}. */
    @Bean
    public ConsumerFactory<String, KycCompletedEvent> kycCompletedConsumerFactory() {
        return new DefaultKafkaConsumerFactory<>(
                commonConsumerProperties(), new StringDeserializer(), jsonDeserializer(KycCompletedEvent.class));
    }

    /** Creates a typed consumer factory that deserializes Kafka messages to {@link FraudCheckedEvent}. */
    @Bean
    public ConsumerFactory<String, FraudCheckedEvent> fraudCheckedConsumerFactory() {
        return new DefaultKafkaConsumerFactory<>(
                commonConsumerProperties(), new StringDeserializer(), jsonDeserializer(FraudCheckedEvent.class));
    }

    /** Creates a typed consumer factory that deserializes Kafka messages to {@link NotificationRequestedEvent}. */
    @Bean
    public ConsumerFactory<String, NotificationRequestedEvent> notificationRequestedConsumerFactory() {
        return new DefaultKafkaConsumerFactory<>(
                commonConsumerProperties(), new StringDeserializer(), jsonDeserializer(NotificationRequestedEvent.class));
    }

    // =========================================================================
    // Typed listener container factories
    // =========================================================================

    /** Creates the listener container factory for AccountOpenedEvent consumers with manual ack and 2 concurrent threads. */
    @Bean(name = "accountOpenedListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, AccountOpenedEvent>
    accountOpenedListenerContainerFactory(
            ConsumerFactory<String, AccountOpenedEvent> accountOpenedConsumerFactory,
            KafkaTemplate<String, Object> kafkaTemplate) {

        ConcurrentKafkaListenerContainerFactory<String, AccountOpenedEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(accountOpenedConsumerFactory);
        factory.setCommonErrorHandler(buildErrorHandler(kafkaTemplate));
        factory.setConcurrency(2);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setSyncCommits(true);
        factory.getContainerProperties().setSyncCommitTimeout(Duration.ofSeconds(5));
        factory.getContainerProperties().setObservationEnabled(true);
        return factory;
    }

    /** Creates the listener container factory for KycCompletedEvent consumers with manual ack and 2 concurrent threads. */
    @Bean(name = "kycCompletedListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, KycCompletedEvent>
    kycCompletedListenerContainerFactory(
            ConsumerFactory<String, KycCompletedEvent> kycCompletedConsumerFactory,
            KafkaTemplate<String, Object> kafkaTemplate) {

        ConcurrentKafkaListenerContainerFactory<String, KycCompletedEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(kycCompletedConsumerFactory);
        factory.setCommonErrorHandler(buildErrorHandler(kafkaTemplate));
        factory.setConcurrency(2);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setSyncCommits(true);
        factory.getContainerProperties().setSyncCommitTimeout(Duration.ofSeconds(5));
        factory.getContainerProperties().setObservationEnabled(true);
        return factory;
    }

    /** Creates the listener container factory for FraudCheckedEvent consumers with manual ack and 2 concurrent threads. */
    @Bean(name = "fraudCheckedListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, FraudCheckedEvent>
    fraudCheckedListenerContainerFactory(
            ConsumerFactory<String, FraudCheckedEvent> fraudCheckedConsumerFactory,
            KafkaTemplate<String, Object> kafkaTemplate) {

        ConcurrentKafkaListenerContainerFactory<String, FraudCheckedEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(fraudCheckedConsumerFactory);
        factory.setCommonErrorHandler(buildErrorHandler(kafkaTemplate));
        factory.setConcurrency(2);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setSyncCommits(true);
        factory.getContainerProperties().setSyncCommitTimeout(Duration.ofSeconds(5));
        factory.getContainerProperties().setObservationEnabled(true);
        return factory;
    }

    /** Creates the listener container factory for NotificationRequestedEvent consumers with manual ack and 2 concurrent threads. */
    @Bean(name = "notificationRequestedListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, NotificationRequestedEvent>
    notificationRequestedListenerContainerFactory(
            ConsumerFactory<String, NotificationRequestedEvent> notificationRequestedConsumerFactory,
            KafkaTemplate<String, Object> kafkaTemplate) {

        ConcurrentKafkaListenerContainerFactory<String, NotificationRequestedEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(notificationRequestedConsumerFactory);
        factory.setCommonErrorHandler(buildErrorHandler(kafkaTemplate));
        factory.setConcurrency(2);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setSyncCommits(true);
        factory.getContainerProperties().setSyncCommitTimeout(Duration.ofSeconds(5));
        factory.getContainerProperties().setObservationEnabled(true);
        return factory;
    }

    /** Creates the generic Object-typed listener container factory used by all 8 domain-grouped audit listeners. */
    @Bean(name = "auditKafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, Object>
    auditKafkaListenerContainerFactory(KafkaTemplate<String, Object> kafkaTemplate) {

        ConsumerFactory<String, Object> factory =
                new DefaultKafkaConsumerFactory<>(commonConsumerProperties(),
                        new StringDeserializer(), jsonDeserializer(Object.class));

        ConcurrentKafkaListenerContainerFactory<String, Object> containerFactory =
                new ConcurrentKafkaListenerContainerFactory<>();
        containerFactory.setConsumerFactory(factory);
        containerFactory.setCommonErrorHandler(buildErrorHandler(kafkaTemplate));
        containerFactory.setConcurrency(2);
        containerFactory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        containerFactory.getContainerProperties().setSyncCommits(true);
        containerFactory.getContainerProperties().setSyncCommitTimeout(Duration.ofSeconds(5));
        containerFactory.getContainerProperties().setObservationEnabled(true);
        return containerFactory;
    }

    // =========================================================================
    // Error handler
    // =========================================================================

    /** Builds an exponential-backoff error handler that routes non-retryable records to a dead-letter topic after 3 attempts. */
    private CommonErrorHandler buildErrorHandler(KafkaTemplate<String, Object> kafkaTemplate) {
        ExponentialBackOff backOff = new ExponentialBackOff(1000L, 2.0);
        backOff.setMaxAttempts(3);
        backOff.setMaxInterval(8000L);

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, ex) -> {
                    log.error("Publishing failed record to DLT. Topic: {}, Partition: {}, Offset: {}, Error: {}",
                            record.topic(), record.partition(), record.offset(), ex.getMessage());
                    return new org.apache.kafka.common.TopicPartition(record.topic() + ".DLT", record.partition());
                });

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, backOff);
        errorHandler.addNotRetryableExceptions(IllegalArgumentException.class, SerializationException.class);
        return errorHandler;
    }

    /** Returns a lambda-based Kafka Deserializer that parses raw bytes into an instance of the specified type using Jackson. */
    private static <T> Deserializer<T> jsonDeserializer(Class<T> type) {
        return (topic, data) -> {
            if (data == null) return null;
            try {
                return MAPPER.readValue(data, type);
            } catch (Exception e) {
                throw new SerializationException("Failed to deserialize JSON to " + type.getSimpleName(), e);
            }
        };
    }
}
