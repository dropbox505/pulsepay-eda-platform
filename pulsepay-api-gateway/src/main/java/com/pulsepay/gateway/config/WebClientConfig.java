package com.pulsepay.gateway.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Spring configuration that provides a load-balanced WebClient builder for service-to-service communication via Eureka.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class WebClientConfig {

    /** Creates a load-balanced WebClient.Builder bean for reactive downstream service calls. */
    @Bean
    @LoadBalanced
    public WebClient.Builder lbWebClientBuilder() {
        return WebClient.builder();
    }
}
