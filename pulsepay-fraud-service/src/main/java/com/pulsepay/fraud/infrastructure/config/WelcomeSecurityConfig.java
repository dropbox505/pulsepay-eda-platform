package com.pulsepay.fraud.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security configuration that permits unauthenticated access to the welcome endpoint with highest priority.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class WelcomeSecurityConfig {

    /** Creates a highest-priority security filter chain that allows all requests to the /welcome endpoint. */
    @Bean
    @Order(1)
    public SecurityFilterChain welcomeFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/v1/fraud/welcome")
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
