package com.pulsepay.account.config;

import com.pulsepay.account.constants.OpenApiConstants;
import com.pulsepay.account.constants.SecurityConstants;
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

    /** Creates the OpenAPI specification bean with API info, servers, and security requirements. */
    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
            .info(apiInfo())
            .externalDocs(externalDocumentation())
            .servers(servers())
            .components(components())
            .addSecurityItem(new SecurityRequirement()
                    .addList(SecurityConstants.OPENAPI_BEARER_SCHEME));
    }

    /** Builds API metadata including title, version, description, contact, and license details. */
    private Info apiInfo() {
        return new Info()
            .title(OpenApiConstants.TITLE)
            .version(OpenApiConstants.VERSION)
            .description(OpenApiConstants.DESCRIPTION)
            .contact(new Contact()
                .name(OpenApiConstants.CONTACT_TEAM)
                .email(OpenApiConstants.CONTACT_EMAIL))
            .license(new License()
                .name(OpenApiConstants.LICENSE_NAME)
                .url(OpenApiConstants.LICENSE_URL));
    }

    /** Returns a link to the external architecture wiki documentation. */
    private ExternalDocumentation externalDocumentation() {
        return new ExternalDocumentation()
            .description(OpenApiConstants.EXTERNAL_DOCUMENTATION_DESCRIPTION)
            .url(OpenApiConstants.EXTERNAL_DOCUMENTATION_URL);
    }

    /** Provides the list of server base URLs for local, staging, and production environments. */
    private List<Server> servers() {
        return List.of(
            new Server().url(OpenApiConstants.LOCAL_SERVER_URL)
                    .description(OpenApiConstants.LOCAL_SERVER_DESCRIPTION),
            new Server().url(OpenApiConstants.STAGING_SERVER_URL)
                    .description(OpenApiConstants.STAGING_SERVER_DESCRIPTION),
            new Server().url(OpenApiConstants.PRODUCTION_SERVER_URL)
                    .description(OpenApiConstants.PRODUCTION_SERVER_DESCRIPTION)
        );
    }

    /** Registers the JWT Bearer authentication security scheme in the OpenAPI components section. */
    private Components components() {
        return new Components()
            .addSecuritySchemes(SecurityConstants.OPENAPI_BEARER_SCHEME,
                new SecurityScheme()
                    .name(SecurityConstants.OPENAPI_BEARER_SCHEME)
                    .type(SecurityScheme.Type.HTTP)
                    .scheme(SecurityConstants.OPENAPI_BEARER_SCHEME_TYPE)
                    .bearerFormat(SecurityConstants.JWT_TOKEN_FORMAT)
                    .description(OpenApiConstants.JWT_AUTH_DESCRIPTION)
            );
    }
}
