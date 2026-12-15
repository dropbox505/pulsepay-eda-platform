package com.pulsepay.account.infrastructure.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.Serializer;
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

import java.nio.charset.StandardCharsets;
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

    // -------------------------------------------------------------------------
    // Connection
    // -------------------------------------------------------------------------

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.application.name:pulsepay-account-service}")
    private String applicationName;

    @Value("${spring.kafka.consumer.group-id:pulsepay-account-service-group}")
    private String consumerGroupId;

    // -------------------------------------------------------------------------
    // Security — credentials are split across two env vars (KAFKA_API_KEY /
    // KAFKA_API_SECRET) so the JAAS config is never stored as a plain string
    // in any YAML file.  Fall back to a pre-built jaas.config string if the
    // username/password vars are absent (e.g. local plain-text Kafka).
    // -------------------------------------------------------------------------

    @Value("${spring.kafka.properties.security.protocol:}")
    private String securityProtocol;

    @Value("${spring.kafka.properties.sasl.mechanism:}")
    private String saslMechanism;

    @Value("${spring.kafka.sasl.username:}")
    private String saslUsername;

    @Value("${spring.kafka.sasl.password:}")
    private String saslPassword;

    // Fallback for environments that still pass the full JAAS string
    @Value("${spring.kafka.properties.sasl.jaas.config:}")
    private String saslJaasConfigFallback;

    // -------------------------------------------------------------------------
    // SSL
    // -------------------------------------------------------------------------

    @Value("${spring.kafka.properties.ssl.endpoint.identification.algorithm:https}")
    private String sslEndpointIdAlgorithm;

    @Value("${spring.kafka.properties.ssl.enabled.protocols:TLSv1.2,TLSv1.3}")
    private String sslEnabledProtocols;

    // Optional: custom CA truststore (self-hosted Kafka or private CA)
    @Value("${spring.kafka.properties.ssl.truststore.location:}")
    private String sslTruststoreLocation;

    @Value("${spring.kafka.properties.ssl.truststore.password:}")
    private String sslTruststorePassword;

    // Optional: mutual TLS (client certificate)
    @Value("${spring.kafka.properties.ssl.keystore.location:}")
    private String sslKeystoreLocation;

    @Value("${spring.kafka.properties.ssl.keystore.password:}")
    private String sslKeystorePassword;

    @Value("${spring.kafka.properties.ssl.key.password:}")
    private String sslKeyPassword;

    // -------------------------------------------------------------------------
    // Tunable timeouts (overridden per environment via YAML)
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
    // Security props builder
    // =========================================================================

    /** Assembles SASL and SSL security properties from injected credentials for Kafka clients. */
    private Map<String, Object> buildSecurityProps() {
        Map<String, Object> props = new HashMap<>();
        if (securityProtocol == null || securityProtocol.isBlank()) return props;

        props.put("security.protocol", securityProtocol);
        props.put("sasl.mechanism", saslMechanism);

        // Build JAAS config from individual credentials (preferred)
        if (!saslUsername.isBlank()) {
            props.put("sasl.jaas.config", String.format(
                "org.apache.kafka.common.security.plain.PlainLoginModule required" +
                " username=\"%s\" password=\"%s\";",
                saslUsername, saslPassword));
        } else if (!saslJaasConfigFallback.isBlank()) {
            props.put("sasl.jaas.config", saslJaasConfigFallback);
        }

        // SSL hardening
        props.put("ssl.endpoint.identification.algorithm", sslEndpointIdAlgorithm);
        props.put("ssl.enabled.protocols", sslEnabledProtocols);

        // Custom truststore (not needed for Confluent Cloud — public CA)
        if (!sslTruststoreLocation.isBlank()) {
            props.put("ssl.truststore.location", sslTruststoreLocation);
            props.put("ssl.truststore.password", sslTruststorePassword);
            props.put("ssl.truststore.type", "JKS");
        }

        // Mutual TLS — client certificate
        if (!sslKeystoreLocation.isBlank()) {
            props.put("ssl.keystore.location", sslKeystoreLocation);
            props.put("ssl.keystore.password", sslKeystorePassword);
            props.put("ssl.key.password", sslKeyPassword);
            props.put("ssl.keystore.type", "JKS");
        }

        return props;
    }

    /** Builds shared TCP connection tuning properties applied to producer, consumer, and admin clients. */
    private Map<String, Object> buildConnectionProps() {
        Map<String, Object> props = new HashMap<>();
        props.put("reconnect.backoff.ms", 1000);
        props.put("reconnect.backoff.max.ms", 10000);
        props.put("connections.max.idle.ms", 540000);  // 9 min — avoids silent TCP drops
        props.put("metadata.max.age.ms", 300000);
        props.put("socket.keepalive.enable", true);
        return props;
    }

    // =========================================================================
    // Producer
    // =========================================================================

    /** Creates an idempotent Kafka producer factory with snappy compression and exactly-once semantics. */
    @Bean
    public ProducerFactory<String, Object> producerFactory(ObjectMapper objectMapper) {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.CLIENT_ID_CONFIG, applicationName + "-producer");
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        // Exactly-once producer semantics (idempotent delivery)
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
        // Up to 5 in-flight requests while keeping ordering (Kafka ≥ 3.0)
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);

        // Throughput / compression
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        props.put(ProducerConfig.LINGER_MS_CONFIG, 5);
        props.put(ProducerConfig.BATCH_SIZE_CONFIG, 32768);  // 32 KB

        // Timeouts (profile-specific via YAML)
        props.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, producerMaxBlockMs);
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, producerRequestTimeoutMs);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, producerDeliveryTimeoutMs);

        props.putAll(buildSecurityProps());
        props.putAll(buildConnectionProps());

        log.info("[Kafka] Producer configured — brokers={}, security={}, clientId={}",
            bootstrapServers,
            securityProtocol.isBlank() ? "PLAINTEXT" : securityProtocol,
            applicationName + "-producer");

        return new DefaultKafkaProducerFactory<>(
            props,
            new StringSerializer(),
            stringOrJsonSerializer(objectMapper));
    }

    /** Creates a KafkaTemplate with Micrometer observation enabled for distributed tracing. */
    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> producerFactory) {
        KafkaTemplate<String, Object> template = new KafkaTemplate<>(producerFactory);
        template.setObservationEnabled(true);  // Micrometer tracing
        return template;
    }

    static Serializer<Object> stringOrJsonSerializer(ObjectMapper objectMapper) {
        return (topic, value) -> {
            if (value == null) {
                return null;
            }
            if (value instanceof String stringValue) {
                return stringValue.getBytes(StandardCharsets.UTF_8);
            }
            try {
                return objectMapper.writeValueAsBytes(value);
            } catch (JsonProcessingException ex) {
                throw new SerializationException("Failed to serialize Kafka value for topic " + topic, ex);
            }
        };
    }

    // =========================================================================
    // Consumer
    // =========================================================================

    /** Creates a Kafka consumer factory with manual commit, read-committed isolation, and tuned session timeouts. */
    @Bean
    public ConsumerFactory<String, String> consumerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.CLIENT_ID_CONFIG, applicationName + "-consumer");
        props.put(ConsumerConfig.GROUP_ID_CONFIG, consumerGroupId);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        // Manual commit — prevents message loss on crash
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        // Only consume messages from committed transactions
        props.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");

        // Throughput
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 100);
        props.put(ConsumerConfig.FETCH_MIN_BYTES_CONFIG, 1024);
        props.put(ConsumerConfig.FETCH_MAX_WAIT_MS_CONFIG, 500);

        // Session / heartbeat — must satisfy: heartbeat < session / 3
        props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 45000);
        props.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, 15000);
        // Allow up to 5 min for a single poll-loop processing batch
        props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, 300000);

        props.putAll(buildSecurityProps());
        props.putAll(buildConnectionProps());

        log.info("[Kafka] Consumer configured — brokers={}, groupId={}", bootstrapServers, consumerGroupId);

        return new DefaultKafkaConsumerFactory<>(props);
    }

    // =========================================================================
    // Admin — topic auto-creation on startup
    // =========================================================================

    /** Creates a KafkaAdmin client used for auto-creating topics on application startup. */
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
        admin.setAutoCreate(true);
        // In production, fail startup if broker is unreachable
        admin.setFatalIfBrokerNotAvailable(adminFailFast);

        log.info("[Kafka] Admin configured — brokers={}, failFast={}", bootstrapServers, adminFailFast);
        return admin;
    }

    // =========================================================================
    // Error handling — DLT + exponential backoff
    // =========================================================================

    /** Creates a DLT recoverer that routes failed records to their corresponding dead-letter topics. */
    @Bean
    public DeadLetterPublishingRecoverer deadLetterPublishingRecoverer(KafkaTemplate<String, Object> template) {
        return new DeadLetterPublishingRecoverer(template, (record, ex) -> {
            log.error("[Kafka] DLT publish — topic={}, key={}, error={}",
                record.topic(), record.key(), ex.getMessage());
            return new org.apache.kafka.common.TopicPartition(record.topic() + ".DLT", -1);
        });
    }

    /** Creates an error handler with exponential backoff retries and non-retryable exception exclusions. */
    @Bean
    public DefaultErrorHandler errorHandler(DeadLetterPublishingRecoverer recoverer) {
        // 1 s → 2 s → 4 s → 8 s (capped), then DLT
        ExponentialBackOff backOff = new ExponentialBackOff(1000L, 2.0);
        backOff.setMaxAttempts(3);
        backOff.setMaxInterval(8000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);

        // These indicate bad data — retrying will never help
        handler.addNotRetryableExceptions(
            com.pulsepay.account.domain.exception.AccountNotFoundException.class,
            com.pulsepay.account.domain.exception.DuplicateAccountException.class,
            IllegalArgumentException.class,
            org.apache.kafka.common.errors.SerializationException.class
        );

        handler.setRetryListeners((record, ex, attempt) ->
            log.warn("[Kafka] Retry attempt={} topic={} partition={} offset={}",
                attempt, record.topic(), record.partition(), record.offset()));

        return handler;
    }

    // =========================================================================
    // Listener container factory
    // =========================================================================

    /** Creates a concurrent listener container factory with manual ack, sync commits, and 3-thread concurrency. */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory(
            ConsumerFactory<String, String> consumerFactory,
            DefaultErrorHandler errorHandler) {

        ConcurrentKafkaListenerContainerFactory<String, String> factory =
            new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        factory.setCommonErrorHandler(errorHandler);

        // Manual ack — commit only after successful processing
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);

        // Synchronous commit with timeout — ensures the offset is durably written
        factory.getContainerProperties().setSyncCommits(true);
        factory.getContainerProperties().setSyncCommitTimeout(Duration.ofSeconds(5));

        // 3 threads × 3 partitions = full parallelism
        factory.setConcurrency(3);

        // Enable Micrometer observation (traces + metrics per topic)
        factory.getContainerProperties().setObservationEnabled(true);

        return factory;
    }
}
