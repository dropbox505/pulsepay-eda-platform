package com.pulsepay.transaction.kafka.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Kafka configuration class that sets up producer, consumer, admin, error handler, and listener container factory beans.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
@EnableKafka
@Slf4j
public class KafkaProducerConfig {

    // -------------------------------------------------------------------------
    // Connection
    // -------------------------------------------------------------------------

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.application.name:pulsepay-transaction-service}")
    private String applicationName;

    @Value("${spring.kafka.consumer.group-id:pulsepay-transaction-service-group}")
    private String consumerGroupId;

    // -------------------------------------------------------------------------
    // Security
    // -------------------------------------------------------------------------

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

    // -------------------------------------------------------------------------
    // SSL
    // -------------------------------------------------------------------------

    @Value("${spring.kafka.properties.ssl.endpoint.identification.algorithm:https}")
    private String sslEndpointIdAlgorithm;

    @Value("${spring.kafka.properties.ssl.enabled.protocols:TLSv1.2,TLSv1.3}")
    private String sslEnabledProtocols;

    @Value("${spring.kafka.properties.ssl.truststore.location:}")
    private String sslTruststoreLocation;

    @Value("${spring.kafka.properties.ssl.truststore.password:}")
    private String sslTruststorePassword;

    @Value("${spring.kafka.properties.ssl.keystore.location:}")
    private String sslKeystoreLocation;

    @Value("${spring.kafka.properties.ssl.keystore.password:}")
    private String sslKeystorePassword;

    @Value("${spring.kafka.properties.ssl.key.password:}")
    private String sslKeyPassword;

    // -------------------------------------------------------------------------
    // Tunable timeouts
    // -------------------------------------------------------------------------

    @Value("${spring.kafka.producer.max-block-ms:30000}")
    private int producerMaxBlockMs;

    @Value("${spring.kafka.producer.request-timeout-ms:30000}")
    private int producerRequestTimeoutMs;

    @Value("${spring.kafka.producer.delivery-timeout-ms:120000}")
    private int producerDeliveryTimeoutMs;

    @Value("${spring.kafka.admin.fail-fast:false}")
    private boolean adminFailFast;

    // =========================================================================
    // Security + connection props builders
    // =========================================================================

    /** Builds a map of Kafka security properties from SASL and SSL configuration values. */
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

        props.put("ssl.endpoint.identification.algorithm", sslEndpointIdAlgorithm);
        props.put("ssl.enabled.protocols", sslEnabledProtocols);

        if (!sslTruststoreLocation.isBlank()) {
            props.put("ssl.truststore.location", sslTruststoreLocation);
            props.put("ssl.truststore.password", sslTruststorePassword);
            props.put("ssl.truststore.type", "JKS");
        }
        if (!sslKeystoreLocation.isBlank()) {
            props.put("ssl.keystore.location", sslKeystoreLocation);
            props.put("ssl.keystore.password", sslKeystorePassword);
            props.put("ssl.key.password", sslKeyPassword);
            props.put("ssl.keystore.type", "JKS");
        }
        return props;
    }

    /** Builds a map of Kafka connection resilience properties including reconnect backoff and idle timeout. */
    private Map<String, Object> buildConnectionProps() {
        Map<String, Object> props = new HashMap<>();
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

    /** Creates an idempotent Kafka ProducerFactory with snappy compression, batching, and security settings. */
    @Bean
    public ProducerFactory<String, String> producerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.CLIENT_ID_CONFIG, applicationName + "-producer");
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        props.put(ProducerConfig.LINGER_MS_CONFIG, 5);
        props.put(ProducerConfig.BATCH_SIZE_CONFIG, 32768);
        props.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, producerMaxBlockMs);
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, producerRequestTimeoutMs);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, producerDeliveryTimeoutMs);
        props.putAll(buildSecurityProps());
        props.putAll(buildConnectionProps());

        log.info("[Kafka/Transaction] Producer configured — brokers={}, security={}, clientId={}",
            bootstrapServers, securityProtocol.isBlank() ? "PLAINTEXT" : securityProtocol,
            applicationName + "-producer");

        return new DefaultKafkaProducerFactory<>(props);
    }

    /** Creates a KafkaTemplate with observation enabled for metrics and tracing integration. */
    @Bean
    public KafkaTemplate<String, String> kafkaTemplate(ProducerFactory<String, String> producerFactory) {
        KafkaTemplate<String, String> template = new KafkaTemplate<>(producerFactory);
        template.setObservationEnabled(true);
        return template;
    }

    // =========================================================================
    // Consumer
    // =========================================================================

    /** Creates a Kafka ConsumerFactory with manual commit, read-committed isolation, and security settings. */
    @Bean
    public ConsumerFactory<String, String> consumerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.CLIENT_ID_CONFIG, applicationName + "-consumer");
        props.put(ConsumerConfig.GROUP_ID_CONFIG, consumerGroupId);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        props.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 100);
        props.put(ConsumerConfig.FETCH_MIN_BYTES_CONFIG, 1024);
        props.put(ConsumerConfig.FETCH_MAX_WAIT_MS_CONFIG, 500);
        props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 45000);
        props.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, 15000);
        props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, 300000);
        props.putAll(buildSecurityProps());
        props.putAll(buildConnectionProps());

        log.info("[Kafka/Transaction] Consumer configured — brokers={}, groupId={}", bootstrapServers, consumerGroupId);

        return new DefaultKafkaConsumerFactory<>(props);
    }

    // =========================================================================
    // Admin
    // =========================================================================

    /** Creates a KafkaAdmin bean for automatic topic management with retry and security configuration. */
    @Bean
    public KafkaAdmin kafkaAdmin() {
        Map<String, Object> props = new HashMap<>();
        props.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(AdminClientConfig.CLIENT_ID_CONFIG, applicationName + "-admin");
        props.put(AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, 30000);
        props.put(AdminClientConfig.RETRIES_CONFIG, 5);
        props.put(AdminClientConfig.RECONNECT_BACKOFF_MS_CONFIG, 1000);
        props.put(AdminClientConfig.RECONNECT_BACKOFF_MAX_MS_CONFIG, 10000);
        props.putAll(buildSecurityProps());

        KafkaAdmin admin = new KafkaAdmin(props);
        admin.setFatalIfBrokerNotAvailable(adminFailFast);
        log.info("[Kafka/Transaction] Admin configured — brokers={}, failFast={}", bootstrapServers, adminFailFast);
        return admin;
    }

    // =========================================================================
    // Error handling
    // =========================================================================

    /** Creates a DeadLetterPublishingRecoverer that routes failed messages to topic-specific DLT partitions. */
    @Bean
    public DeadLetterPublishingRecoverer deadLetterPublishingRecoverer(KafkaTemplate<String, String> template) {
        return new DeadLetterPublishingRecoverer(template, (record, ex) -> {
            log.error("[Kafka/Transaction] DLT publish — topic={}, key={}, error={}",
                record.topic(), record.key(), ex.getMessage());
            return new org.apache.kafka.common.TopicPartition(record.topic() + ".DLT", -1);
        });
    }

    /** Creates a DefaultErrorHandler with exponential backoff retry and DLT publishing for unrecoverable failures. */
    @Bean
    public DefaultErrorHandler errorHandler(DeadLetterPublishingRecoverer recoverer) {
        ExponentialBackOff backOff = new ExponentialBackOff(1000L, 2.0);
        backOff.setMaxAttempts(3);
        backOff.setMaxInterval(8000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(IllegalArgumentException.class, SerializationException.class);
        handler.setRetryListeners((record, ex, attempt) ->
            log.warn("[Kafka/Transaction] Retry attempt={} topic={} partition={} offset={}",
                attempt, record.topic(), record.partition(), record.offset()));
        return handler;
    }

    // =========================================================================
    // Listener container factory
    // =========================================================================

    /** Creates a ConcurrentKafkaListenerContainerFactory with manual ack mode, 3 concurrent threads, and observation enabled. */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory(
            ConsumerFactory<String, String> consumerFactory,
            DefaultErrorHandler errorHandler) {

        ConcurrentKafkaListenerContainerFactory<String, String> factory =
            new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        factory.setCommonErrorHandler(errorHandler);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setSyncCommits(true);
        factory.getContainerProperties().setSyncCommitTimeout(Duration.ofSeconds(5));
        factory.setConcurrency(3);
        factory.getContainerProperties().setObservationEnabled(true);
        return factory;
    }
}
