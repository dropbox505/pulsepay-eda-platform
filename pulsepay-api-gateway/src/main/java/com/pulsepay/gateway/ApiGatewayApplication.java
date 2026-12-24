package com.pulsepay.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
// import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
// import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryClientAutoConfiguration;

/**
 * Spring Boot entry point for the PulsePay API Gateway — single entry point for all client traffic with JWT auth, rate limiting, and circuit breakers.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@SpringBootApplication
// @SpringBootApplication(exclude = {SimpleDiscoveryClientAutoConfiguration.class})
// @EnableDiscoveryClient
public class ApiGatewayApplication {

    /** Launches the PulsePay API Gateway application. */
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
