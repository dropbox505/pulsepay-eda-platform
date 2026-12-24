package com.pulsepay.user.kafka.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.HashMap;
import java.util.Map;

/**
 * Kafka configuration for the User Service defining producer factory, Kafka template, and admin client beans.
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

    @Value("${spring.application.name:pulsepay-user-service}")
    private String applicationName;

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

    /** Builds Kafka security properties (SASL/SSL) from configuration values. */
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

    /** Builds Kafka connection resilience properties including reconnect backoff and idle connection settings. */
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
    // Producer (producer-only service — user-service only publishes events)
    // =========================================================================

    /** Creates an idempotent Kafka producer factory with JSON serialisation and tuned timeout settings. */
    @Bean
    public ProducerFactory<Object, Object> kafkaProducerFactory() {
        Map<String, Object> configs = new HashMap<>();
        configs.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        configs.put(ProducerConfig.CLIENT_ID_CONFIG, applicationName + "-producer");
        configs.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configs.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        configs.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        configs.put(ProducerConfig.ACKS_CONFIG, "all");
        configs.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
        configs.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        configs.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        configs.put(ProducerConfig.LINGER_MS_CONFIG, 5);
        configs.put(ProducerConfig.BATCH_SIZE_CONFIG, 32768);
        configs.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, producerMaxBlockMs);
        configs.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, producerRequestTimeoutMs);
        configs.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, producerDeliveryTimeoutMs);
        configs.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, false);
        configs.putAll(buildSecurityProps());
        configs.putAll(buildConnectionProps());

        log.info("[Kafka/User] Producer configured — brokers={}, security={}, clientId={}",
            bootstrapServers, securityProtocol.isBlank() ? "PLAINTEXT" : securityProtocol,
            applicationName + "-producer");

        return new DefaultKafkaProducerFactory<>(configs);
    }

    /** Creates the KafkaTemplate bean used to publish events, with observation enabled. */
    @Bean
    public KafkaTemplate<Object, Object> kafkaTemplate(ProducerFactory<Object, Object> kafkaProducerFactory) {
        KafkaTemplate<Object, Object> template = new KafkaTemplate<>(kafkaProducerFactory);
        template.setObservationEnabled(true);
        return template;
    }

    // =========================================================================
    // Admin
    // =========================================================================

    /** Creates the KafkaAdmin bean used to provision declared user-event topics. */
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
        admin.setFatalIfBrokerNotAvailable(adminFailFast);
        log.info("[Kafka/User] Admin configured — brokers={}, failFast={}", bootstrapServers, adminFailFast);
        return admin;
    }

}
