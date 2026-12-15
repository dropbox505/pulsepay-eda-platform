package com.pulsepay.gateway.controller;

import com.pulsepay.gateway.service.OpenApiAggregatorService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import reactor.core.publisher.Mono;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentationControllerTest {

    @Mock private OpenApiAggregatorService aggregatorService;
    @InjectMocks private DocumentationController controller;

    @Test
    void aggregatedApiDocs_returns_ok_with_spec() {
        when(aggregatorService.getAggregatedSpec())
                .thenReturn(Mono.just(Map.of("openapi", "3.0.0", "info", Map.of("title", "PulsePay"))));

        ResponseEntity<Map<String, Object>> response = controller.aggregatedApiDocs().block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsKey("openapi");
    }

    @Test
    void aggregatedApiDocs_service_error_returns_503() {
        when(aggregatorService.getAggregatedSpec())
                .thenReturn(Mono.error(new RuntimeException("Service unavailable")));

        ResponseEntity<Map<String, Object>> response = controller.aggregatedApiDocs().block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).containsKey("error");
    }

    @Test
    void docsPortal_returns_html() {
        ResponseEntity<String> response = controller.docsPortal().block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("PulsePay");
        assertThat(response.getBody()).contains("<!DOCTYPE html>");
    }

    @Test
    void swaggerConfig_returns_config_map() {
        ResponseEntity<Map<String, Object>> response = controller.swaggerConfig().block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsKey("url");
        assertThat(response.getBody().get("url")).isEqualTo("/v3/api-docs");
    }

    @Test
    void refreshCache_invalidates_and_returns_message() {
        doNothing().when(aggregatorService).invalidateCache();

        ResponseEntity<Map<String, Object>> response = controller.refreshCache().block();

        verify(aggregatorService).invalidateCache();
        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsKey("message");
    }
}
