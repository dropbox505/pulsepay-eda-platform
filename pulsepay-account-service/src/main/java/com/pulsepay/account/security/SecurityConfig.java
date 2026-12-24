package com.pulsepay.account.security;

import com.pulsepay.account.constants.AccountApiPaths;
import com.pulsepay.account.constants.HttpHeaderConstants;
import com.pulsepay.account.constants.SecurityConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Spring Security configuration that enforces stateless JWT authentication and configures CORS for all protected endpoints.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final JwtAuthEntryPoint jwtAuthEntryPoint;

    @Value("${cors.allowed-origins:http://localhost:3000,http://localhost:4200}")
    private List<String> allowedOrigins;

    /** Creates a BCryptPasswordEncoder with strength 12 for password hashing. */
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(SecurityConstants.BCRYPT_STRENGTH);
    }

    /** Configures the security filter chain with stateless sessions, JWT filter, and endpoint authorization rules. */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex ->
                ex.authenticationEntryPoint(jwtAuthEntryPoint))
            .authorizeHttpRequests(auth -> auth
                // Health and monitoring
                .requestMatchers(AccountApiPaths.ACTUATOR_HEALTH, AccountApiPaths.ACTUATOR_INFO).permitAll()
                // OpenAPI / Swagger
                .requestMatchers(
                    AccountApiPaths.SWAGGER_UI,
                    AccountApiPaths.SWAGGER_UI_HTML,
                    AccountApiPaths.OPENAPI_DOCS,
                    AccountApiPaths.OPENAPI_YAML
                ).permitAll()
                // All other endpoints require authentication
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /** Creates a CORS configuration source allowing the configured origins and standard HTTP methods. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of(
                HttpMethod.GET.name(),
                HttpMethod.POST.name(),
                HttpMethod.PUT.name(),
                HttpMethod.PATCH.name(),
                HttpMethod.DELETE.name(),
                HttpMethod.OPTIONS.name()));
        config.setAllowedHeaders(List.of(
            HttpHeaderConstants.AUTHORIZATION,
            HttpHeaderConstants.CONTENT_TYPE,
            HttpHeaderConstants.ACCEPT,
            HttpHeaderConstants.REQUESTED_WITH,
            HttpHeaderConstants.CORRELATION_ID,
            HttpHeaderConstants.REQUEST_ID
        ));
        config.setExposedHeaders(List.of(
                HttpHeaderConstants.AUTHORIZATION,
                HttpHeaderConstants.CORRELATION_ID));
        config.setAllowCredentials(true);
        config.setMaxAge(SecurityConstants.CORS_MAX_AGE_SECONDS);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration(AccountApiPaths.ALL_PATHS, config);
        return source;
    }
}
