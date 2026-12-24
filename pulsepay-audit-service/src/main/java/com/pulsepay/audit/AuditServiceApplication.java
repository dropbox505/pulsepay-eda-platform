package com.pulsepay.audit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
// import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryClientAutoConfiguration;

/**
 * Entry point for the PulsePay Audit Service Spring Boot application.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@SpringBootApplication
// @SpringBootApplication(exclude = {SimpleDiscoveryClientAutoConfiguration.class})
public class AuditServiceApplication {

    /** Bootstraps the Spring application context and starts the embedded server. */
    public static void main(String[] args) {
        SpringApplication.run(AuditServiceApplication.class, args);
    }
}
