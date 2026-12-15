package com.pulsepay.transaction.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration class for OpenAPI 3 documentation setup including security schemes and API metadata.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class OpenApiConfig {

    /** Creates and configures the OpenAPI bean with API info, JWT bearer security, and contact details. */
    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PulsePay Transaction Service API")
                        .description("Event-driven banking transaction processing — transfers, deposits, withdrawals, reversals")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("PulsePay Platform Team")
                                .email("platform@pulsepay.com")))
                .addSecurityItem(new SecurityRequirement().addList("Bearer Authentication"))
                .components(new Components()
                        .addSecuritySchemes("Bearer Authentication",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }
}
