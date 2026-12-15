package com.pulsepay.user.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI/Swagger configuration defining the User Service API metadata and JWT bearer authentication scheme.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "PulsePay User Service API", version = "1.0.0",
                description = "User registration, authentication, and profile management"),
        servers = {
                @Server(url = "http://localhost:8088", description = "Direct"),
                @Server(url = "http://localhost:8080", description = "API Gateway")
        },
        security = @SecurityRequirement(name = "bearerAuth")
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        in = SecuritySchemeIn.HEADER
)
public class OpenApiConfig {}
