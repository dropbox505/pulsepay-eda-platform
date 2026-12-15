package com.pulsepay.audit.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security configuration that sets up a stateless, CSRF-disabled filter chain for the Audit Service REST API.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Configures a stateless security filter chain that permits all inbound HTTP requests. */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // Stateless — no session required
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // Disable CSRF — not needed for REST API
            .csrf(AbstractHttpConfigurer::disable)
            // Permit all requests (dev mode — replace with JWT/OAuth2 in production)
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());

        return http.build();
    }
}
