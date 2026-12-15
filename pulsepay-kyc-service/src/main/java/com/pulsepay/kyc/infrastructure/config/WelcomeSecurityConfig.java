package com.pulsepay.kyc.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * High-priority security configuration that permits unauthenticated access to the KYC welcome health-check endpoint.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class WelcomeSecurityConfig {

    /** Configures a first-order security filter chain allowing all requests to the welcome endpoint without authentication. */
    @Bean
    @Order(1)
    public SecurityFilterChain welcomeFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/v1/kyc/welcome")
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
