package com.pulsepay.account.infrastructure.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI grouping configuration that exposes all account service endpoints under the "account" API group.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class SwaggerGroupConfig {

    /** Creates a grouped OpenAPI definition scanned from the com.pulsepay.account package. */
    @Bean
    public GroupedOpenApi accountApi() {
        return GroupedOpenApi.builder()
                .group("account")
                .packagesToScan("com.pulsepay.account")
                .build();
    }
}
