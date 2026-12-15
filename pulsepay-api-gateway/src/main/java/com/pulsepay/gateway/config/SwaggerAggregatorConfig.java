package com.pulsepay.gateway.config;

import org.springframework.context.annotation.Configuration;

/**
 * Marker configuration for the OpenAPI aggregation strategy — delegates spec generation to OpenApiAggregatorService and DocumentationController.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class SwaggerAggregatorConfig {
    // Intentionally empty — aggregation is handled by OpenApiAggregatorService + DocumentationController
}
