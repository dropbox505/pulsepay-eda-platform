package com.pulsepay.account.infrastructure.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * High-priority security configuration that permits unauthenticated access to the welcome health-check endpoint.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class WelcomeSecurityConfig {

    /** Creates a security filter chain that allows all requests to the welcome endpoint without authentication. */
    @Bean
    @Order(1)
    public SecurityFilterChain welcomeFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/v1/accounts/welcome")
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
