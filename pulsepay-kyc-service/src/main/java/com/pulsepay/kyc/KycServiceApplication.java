package com.pulsepay.kyc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
// import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryClientAutoConfiguration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Entry point for the PulsePay KYC Service, bootstrapping the Spring Boot application with Kafka and async support.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@SpringBootApplication
// @SpringBootApplication(exclude = {SimpleDiscoveryClientAutoConfiguration.class})
@EnableKafka
@EnableAsync
public class KycServiceApplication {
    /** Launches the KYC Service Spring Boot application. */
    public static void main(String[] args) {
        SpringApplication.run(KycServiceApplication.class, args);
    }
}
