package com.pulsepay.kyc.infrastructure.config;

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
 * Spring Security configuration defining stateless HTTP Basic authentication and in-memory user accounts for the KYC service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /** Configures the security filter chain with stateless sessions, CSRF disabled, and HTTP Basic authentication. */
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

    /** Provides an in-memory UserDetailsService with predefined kyc_officer, admin, and api_user accounts. */
    @Bean
    public UserDetailsService userDetailsService() {
        var kycOfficer = User.builder()
            .username("kyc_officer")
            .password(passwordEncoder().encode("officer123"))
            .roles("KYC_OFFICER")
            .build();

        var admin = User.builder()
            .username("admin")
            .password(passwordEncoder().encode("admin123"))
            .roles("ADMIN", "KYC_OFFICER")
            .build();

        var apiUser = User.builder()
            .username("api_user")
            .password(passwordEncoder().encode("api123"))
            .roles("USER")
            .build();

        return new InMemoryUserDetailsManager(kycOfficer, admin, apiUser);
    }

    /** Returns a BCryptPasswordEncoder bean for password hashing. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
