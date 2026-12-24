package com.pulsepay.transaction;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
// import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryClientAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main entry point for the PulsePay Transaction Service Spring Boot application.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@SpringBootApplication
// @SpringBootApplication(exclude = {SimpleDiscoveryClientAutoConfiguration.class})
@EnableFeignClients
@EnableJpaAuditing
@EnableScheduling
public class TransactionServiceApplication {

    /** Bootstraps the Spring Boot application context and starts the transaction service. */
    public static void main(String[] args) {
        SpringApplication.run(TransactionServiceApplication.class, args);
    }
}
