package com.pulsepay.audit.infrastructure.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * SpringDoc configuration that groups all audit-service endpoints under a single Swagger UI API group.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class SwaggerGroupConfig {

    /** Creates and registers the grouped OpenAPI definition for all audit-service controllers. */
    @Bean
    public GroupedOpenApi auditApi() {
        return GroupedOpenApi.builder()
                .group("audit")
                .packagesToScan("com.pulsepay.audit")
                .build();
    }
}
