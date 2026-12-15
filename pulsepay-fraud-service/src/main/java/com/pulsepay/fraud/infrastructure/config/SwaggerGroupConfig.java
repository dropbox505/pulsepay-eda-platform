package com.pulsepay.fraud.infrastructure.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration class that registers the fraud service API group for Swagger/OpenAPI documentation.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class SwaggerGroupConfig {

    /** Creates a GroupedOpenApi bean scoping Swagger documentation to the fraud service package. */
    @Bean
    public GroupedOpenApi fraudApi() {
        return GroupedOpenApi.builder()
                .group("fraud")
                .packagesToScan("com.pulsepay.fraud")
                .build();
    }
}
