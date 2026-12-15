package com.pulsepay.fraud.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.Serializer;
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
 * Kafka infrastructure configuration providing producer, consumer, admin, error handler, and listener container factory beans.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
@EnableKafka
@Slf4j
public class KafkaConfig {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    // -------------------------------------------------------------------------
    // Connection
    // -------------------------------------------------------------------------

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.application.name:pulsepay-fraud-service}")
    private String applicationName;

    @Value("${spring.kafka.consumer.group-id:pulsepay-fraud-service-group}")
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

    /** Builds a map of SASL and SSL security properties when a security protocol is configured. */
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

    /** Builds a map of TCP connection tuning properties for reconnect backoff and idle timeout. */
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

    /** Creates an idempotent Kafka ProducerFactory with snappy compression and configurable timeout settings. */
    @Bean
    public ProducerFactory<String, Object> producerFactory() {
        Map<String, Object> config = new HashMap<>();
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.CLIENT_ID_CONFIG, applicationName + "-producer");
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        config.put(ProducerConfig.ACKS_CONFIG, "all");
        config.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
        config.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        config.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        config.put(ProducerConfig.LINGER_MS_CONFIG, 5);
        config.put(ProducerConfig.BATCH_SIZE_CONFIG, 32768);
        config.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, producerMaxBlockMs);
        config.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, producerRequestTimeoutMs);
        config.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, producerDeliveryTimeoutMs);
        config.putAll(buildSecurityProps());
        config.putAll(buildConnectionProps());

        log.info("[Kafka/Fraud] Producer configured — brokers={}, security={}, clientId={}",
            bootstrapServers, securityProtocol.isBlank() ? "PLAINTEXT" : securityProtocol,
            applicationName + "-producer");

        return new DefaultKafkaProducerFactory<>(config, new StringSerializer(), jsonSerializer());
    }

    /** Creates a KafkaTemplate bean with observation enabled for metrics and tracing. */
    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate() {
        KafkaTemplate<String, Object> template = new KafkaTemplate<>(producerFactory());
        template.setObservationEnabled(true);
        return template;
    }

    // =========================================================================
    // Consumer
    // =========================================================================

    /** Creates a Kafka ConsumerFactory configured for manual commit, read-committed isolation, and no auto-commit. */
    @Bean
    public ConsumerFactory<String, Object> consumerFactory() {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ConsumerConfig.CLIENT_ID_CONFIG, applicationName + "-consumer");
        config.put(ConsumerConfig.GROUP_ID_CONFIG, consumerGroupId);
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        config.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
        config.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 100);
        config.put(ConsumerConfig.FETCH_MIN_BYTES_CONFIG, 1024);
        config.put(ConsumerConfig.FETCH_MAX_WAIT_MS_CONFIG, 500);
        config.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 45000);
        config.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, 15000);
        config.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, 300000);
        config.putAll(buildSecurityProps());
        config.putAll(buildConnectionProps());

        log.info("[Kafka/Fraud] Consumer configured — brokers={}, groupId={}", bootstrapServers, consumerGroupId);

        return new DefaultKafkaConsumerFactory<>(config, new StringDeserializer(), jsonDeserializer(Object.class));
    }

    // =========================================================================
    // Admin
    // =========================================================================

    /** Creates a KafkaAdmin bean for programmatic topic management with configurable fail-fast behaviour. */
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
        log.info("[Kafka/Fraud] Admin configured — brokers={}, failFast={}", bootstrapServers, adminFailFast);
        return admin;
    }

    // =========================================================================
    // Error handling
    // =========================================================================

    /** Creates a DeadLetterPublishingRecoverer that routes failed messages to the corresponding .DLT topic. */
    @Bean
    public DeadLetterPublishingRecoverer deadLetterPublishingRecoverer(KafkaTemplate<String, Object> template) {
        return new DeadLetterPublishingRecoverer(template, (record, ex) -> {
            log.error("[Kafka/Fraud] DLT publish — topic={}, key={}, error={}",
                record.topic(), record.key(), ex.getMessage());
            return new org.apache.kafka.common.TopicPartition(record.topic() + ".DLT", -1);
        });
    }

    /** Configures a DefaultErrorHandler with exponential backoff retries and non-retryable exception exclusions. */
    @Bean
    public DefaultErrorHandler errorHandler(DeadLetterPublishingRecoverer recoverer) {
        ExponentialBackOff backOff = new ExponentialBackOff(1000L, 2.0);
        backOff.setMaxAttempts(3);
        backOff.setMaxInterval(8000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(IllegalArgumentException.class, SerializationException.class);
        handler.setRetryListeners((record, ex, attempt) ->
            log.warn("[Kafka/Fraud] Retry attempt={} topic={} partition={} offset={}",
                attempt, record.topic(), record.partition(), record.offset()));
        return handler;
    }

    // =========================================================================
    // Listener container factory
    // =========================================================================

    /** Creates a concurrent Kafka listener container factory with manual acknowledgment and three concurrent threads. */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, Object> kafkaListenerContainerFactory(
            ConsumerFactory<String, Object> consumerFactory,
            DefaultErrorHandler errorHandler) {

        ConcurrentKafkaListenerContainerFactory<String, Object> factory =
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

    // =========================================================================
    // JSON ser/deser (kept as static methods — existing pattern)
    // =========================================================================

    /** Returns a Kafka Serializer that serializes any object to JSON bytes using the shared ObjectMapper. */
    static Serializer<Object> jsonSerializer() {
        return (topic, data) -> {
            if (data == null) return null;
            try {
                return MAPPER.writeValueAsBytes(data);
            } catch (Exception e) {
                throw new SerializationException("Failed to serialize to JSON", e);
            }
        };
    }

    /** Returns a Kafka Deserializer that deserializes JSON bytes into the specified target type using the shared ObjectMapper. */
    static <T> Deserializer<T> jsonDeserializer(Class<T> type) {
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
