package com.pulsepay.notification.infrastructure.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration class that registers a Springdoc OpenAPI group for the Notification Service Swagger UI.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class SwaggerGroupConfig {

    /** Creates a grouped OpenAPI definition scanned from the notification package for Swagger documentation. */
    @Bean
    public GroupedOpenApi notificationApi() {
        return GroupedOpenApi.builder()
                .group("notification")
                .packagesToScan("com.pulsepay.notification")
                .build();
    }
}
