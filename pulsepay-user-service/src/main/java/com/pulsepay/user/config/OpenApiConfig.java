package com.pulsepay.user.config;

import com.pulsepay.user.constants.OpenApiConstants;
import com.pulsepay.user.constants.SecurityConstants;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI/Swagger configuration defining the User Service API metadata and JWT bearer authentication scheme.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI userServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title(OpenApiConstants.TITLE)
                        .version(OpenApiConstants.VERSION)
                        .description(OpenApiConstants.DESCRIPTION))
                .servers(List.of(
                        new Server().url(OpenApiConstants.DIRECT_URL)
                                .description(OpenApiConstants.DIRECT_DESCRIPTION),
                        new Server().url(OpenApiConstants.GATEWAY_URL)
                                .description(OpenApiConstants.GATEWAY_DESCRIPTION)))
                .components(new Components().addSecuritySchemes(
                        SecurityConstants.OPENAPI_BEARER_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme(SecurityConstants.OPENAPI_BEARER_SCHEME_TYPE)
                                .bearerFormat(SecurityConstants.JWT_TOKEN_FORMAT)
                                .in(SecurityScheme.In.HEADER)))
                .addSecurityItem(new SecurityRequirement()
                        .addList(SecurityConstants.OPENAPI_BEARER_SCHEME));
    }
}
