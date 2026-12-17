package com.pulsepay.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryClientAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Boot entry point for the PulsePay User Service application.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@SpringBootApplication(exclude = {SimpleDiscoveryClientAutoConfiguration.class})
@ConfigurationPropertiesScan
@EnableScheduling
public class UserServiceApplication {
    /** Bootstraps the PulsePay User Service Spring Boot application. */
    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
