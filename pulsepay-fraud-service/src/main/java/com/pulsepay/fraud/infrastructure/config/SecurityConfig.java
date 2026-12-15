package com.pulsepay.fraud.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security configuration class defining HTTP security rules, in-memory user details, and password encoding for the fraud service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /** Configures stateless HTTP security with Basic Auth and permits actuator and Swagger endpoints. */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/**", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .anyRequest().authenticated()
            )
            .httpBasic(basic -> {});

        return http.build();
    }

    /** Provides an in-memory UserDetailsService with pre-configured fraud_analyst, admin, and api_user accounts. */
    @Bean
    public UserDetailsService userDetailsService() {
        var fraudAnalyst = User.builder()
            .username("fraud_analyst")
            .password(passwordEncoder().encode("analyst123"))
            .roles("FRAUD_ANALYST")
            .build();

        var admin = User.builder()
            .username("admin")
            .password(passwordEncoder().encode("admin123"))
            .roles("ADMIN", "FRAUD_ANALYST")
            .build();

        var apiUser = User.builder()
            .username("api_user")
            .password(passwordEncoder().encode("api123"))
            .roles("USER")
            .build();

        return new InMemoryUserDetailsManager(fraudAnalyst, admin, apiUser);
    }

    /** Creates a BCryptPasswordEncoder bean for secure password hashing. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
