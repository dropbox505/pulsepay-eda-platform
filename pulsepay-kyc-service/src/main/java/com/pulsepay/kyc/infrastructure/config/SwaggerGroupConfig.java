package com.pulsepay.kyc.infrastructure.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger/OpenAPI group configuration registering the KYC API group for Springdoc-generated API documentation.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class SwaggerGroupConfig {

    /** Creates a GroupedOpenApi bean that scans the KYC package and groups all endpoints under "kyc". */
    @Bean
    public GroupedOpenApi kycApi() {
        return GroupedOpenApi.builder()
                .group("kyc")
                .packagesToScan("com.pulsepay.kyc")
                .build();
    }
}
