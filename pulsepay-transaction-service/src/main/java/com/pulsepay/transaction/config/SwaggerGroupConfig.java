package com.pulsepay.transaction.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Springdoc OpenAPI configuration that groups all transaction service endpoints under a single Swagger API group.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class SwaggerGroupConfig {

    /** Creates and configures the GroupedOpenApi bean for the transaction service API documentation group. */
    @Bean
    public GroupedOpenApi transactionApi() {
        return GroupedOpenApi.builder()
                .group("transaction")
                .packagesToScan("com.pulsepay.transaction")
                .build();
    }
}
