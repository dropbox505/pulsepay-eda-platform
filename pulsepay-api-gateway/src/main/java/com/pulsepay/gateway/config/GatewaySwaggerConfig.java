package com.pulsepay.gateway.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springdoc.core.properties.AbstractSwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigParameters;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.HashSet;
import java.util.Set;

/**
 * Gateway-level Swagger UI configuration that dynamically registers each service route as a separate API spec URL.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "PulsePay Banking Platform — Unified API",
                version = "1.0.0",
                description = "Centralized API documentation for all PulsePay microservices"
        )
)
public class GatewaySwaggerConfig {

    /** Provides the SwaggerUiConfigParameters bean required by SpringDoc for Swagger UI initialization. */
    @Bean
    public SwaggerUiConfigParameters swaggerUiConfigParameters() {
        return new SwaggerUiConfigParameters(new SwaggerUiConfigProperties());
    }

    /** Builds SwaggerUiConfigProperties with per-service API spec URLs derived from gateway route definitions. */
    @Bean
    @Primary
    public SwaggerUiConfigProperties swaggerUiConfigProperties(RouteDefinitionLocator locator) {
        SwaggerUiConfigProperties config = new SwaggerUiConfigProperties();

        Set<AbstractSwaggerUiConfigProperties.SwaggerUrl> urls = new HashSet<>();

        locator.getRouteDefinitions().subscribe(routeDefinition -> {
            String routeId = routeDefinition.getId();
            if (!routeId.contains("swagger")
                    && !routeId.contains("api-docs")
                    && !routeId.contains("auth")) {
                AbstractSwaggerUiConfigProperties.SwaggerUrl url =
                        new AbstractSwaggerUiConfigProperties.SwaggerUrl();
                url.setName(routeId);
                url.setUrl("/v3/api-docs/" + routeId.replace("-service", ""));
                urls.add(url);
            }
        });

        config.setUrls(urls);
        return config;
    }
}
