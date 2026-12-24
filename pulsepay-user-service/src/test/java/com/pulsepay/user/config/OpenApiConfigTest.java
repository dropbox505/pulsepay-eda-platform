package com.pulsepay.user.config;

import com.pulsepay.user.constants.OpenApiConstants;
import com.pulsepay.user.constants.SecurityConstants;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OpenApiConfigTest {

    @Test
    void retainsMetadataServersAndGlobalBearerSecurity() {
        OpenAPI openApi = new OpenApiConfig().userServiceOpenApi();

        assertEquals(OpenApiConstants.TITLE, openApi.getInfo().getTitle());
        assertEquals(List.of(OpenApiConstants.DIRECT_URL, OpenApiConstants.GATEWAY_URL),
                openApi.getServers().stream().map(server -> server.getUrl()).toList());
        SecurityScheme scheme = openApi.getComponents().getSecuritySchemes()
                .get(SecurityConstants.OPENAPI_BEARER_SCHEME);
        assertEquals(SecurityScheme.Type.HTTP, scheme.getType());
        assertEquals(SecurityConstants.OPENAPI_BEARER_SCHEME_TYPE, scheme.getScheme());
        assertEquals(SecurityConstants.JWT_TOKEN_FORMAT, scheme.getBearerFormat());
        assertEquals(List.of(SecurityConstants.OPENAPI_BEARER_SCHEME),
                openApi.getSecurity().getFirst().keySet().stream().toList());
    }
}
