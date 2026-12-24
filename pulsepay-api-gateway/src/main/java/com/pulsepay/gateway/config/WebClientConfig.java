package com.pulsepay.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Spring configuration that provides a WebClient builder for direct service-to-service communication.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class WebClientConfig {

    /** Creates a WebClient.Builder for direct downstream service calls. */
    @Bean
    // @LoadBalanced
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }
}
