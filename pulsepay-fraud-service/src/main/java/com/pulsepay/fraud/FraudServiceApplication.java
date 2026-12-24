package com.pulsepay.fraud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
// import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryClientAutoConfiguration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Spring Boot entry point for the PulsePay Fraud Service, enabling Kafka and async processing.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@SpringBootApplication
// @SpringBootApplication(exclude = {SimpleDiscoveryClientAutoConfiguration.class})
@EnableKafka
@EnableAsync
public class FraudServiceApplication {
    /** Bootstraps the Fraud Service Spring Boot application. */
    public static void main(String[] args) {
        SpringApplication.run(FraudServiceApplication.class, args);
    }
}
