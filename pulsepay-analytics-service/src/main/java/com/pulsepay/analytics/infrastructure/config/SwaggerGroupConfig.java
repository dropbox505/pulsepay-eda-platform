package com.pulsepay.analytics.infrastructure.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * SpringDoc configuration that registers a named OpenAPI group for all analytics service endpoints.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class SwaggerGroupConfig {

    /** Creates a grouped OpenAPI definition covering all classes in the com.pulsepay.analytics package. */
    @Bean
    public GroupedOpenApi analyticsApi() {
        return GroupedOpenApi.builder()
                .group("analytics")
                .packagesToScan("com.pulsepay.analytics")
                .build();
    }
}
