package com.pulsepay.account.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI/Swagger configuration defining API metadata, server URLs, and JWT bearer authentication scheme.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "bearerAuth";

    /** Creates the OpenAPI specification bean with API info, servers, and security requirements. */
    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
            .info(apiInfo())
            .externalDocs(externalDocumentation())
            .servers(servers())
            .components(components())
            .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME));
    }

    /** Builds API metadata including title, version, description, contact, and license details. */
    private Info apiInfo() {
        return new Info()
            .title("Account Service API")
            .version("1.0.0")
            .description("""
                Core Account Service for the EDA PulsePay.

                Features:
                - Account opening with Saga pattern orchestration
                - OTP-based authentication with JWT
                - KYC and Fraud check integration
                - Outbox Pattern for guaranteed event delivery
                - CQRS with read/write separation
                - Redis caching for performance
                """)
            .contact(new Contact()
                .name("PulsePay Team")
                .email("banking-platform@example.com"))
            .license(new License()
                .name("Private - Internal Use Only")
                .url("https://internal.banking.example.com"));
    }

    /** Returns a link to the external architecture wiki documentation. */
    private ExternalDocumentation externalDocumentation() {
        return new ExternalDocumentation()
            .description("EDA PulsePay Architecture Wiki")
            .url("https://wiki.internal.banking.example.com/account-service");
    }

    /** Provides the list of server base URLs for local, staging, and production environments. */
    private List<Server> servers() {
        return List.of(
            new Server().url("http://localhost:8081").description("Local Development"),
            new Server().url("https://api-staging.banking.example.com").description("Staging"),
            new Server().url("https://api.banking.example.com").description("Production")
        );
    }

    /** Registers the JWT Bearer authentication security scheme in the OpenAPI components section. */
    private Components components() {
        return new Components()
            .addSecuritySchemes(SECURITY_SCHEME_NAME,
                new SecurityScheme()
                    .name(SECURITY_SCHEME_NAME)
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("JWT")
                    .description("""
                        JWT Bearer token authentication.

                        Flow:
                        1. Register customer via POST /api/v1/auth/register
                        2. Send OTP via POST /api/v1/auth/send-otp
                        3. Login via POST /api/v1/auth/login to receive JWT token
                        4. Use the token as: Authorization: Bearer <token>
                        """)
            );
    }
}
