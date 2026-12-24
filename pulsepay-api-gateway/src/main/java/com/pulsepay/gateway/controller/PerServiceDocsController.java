package com.pulsepay.gateway.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import com.pulsepay.gateway.config.DirectServiceUrls;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * REST controller that proxies per-service OpenAPI specs at {@code /v3/api-docs/{serviceId}} by fetching them from each downstream service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@RestController
public class PerServiceDocsController {

    private static final Duration FETCH_TIMEOUT = Duration.ofSeconds(5);

    private static final Map<String, String> SERVICE_MAP = Map.of(
            "account",      "pulsepay-account-service",
            "kyc",          "pulsepay-kyc-service",
            "transaction",  "pulsepay-transaction-service",
            "fraud",        "pulsepay-fraud-service",
            "notification", "pulsepay-notification-service",
            "audit",        "pulsepay-audit-service",
            "analytics",    "pulsepay-analytics-service",
            "user",         "pulsepay-user-service"
    );

    private final WebClient.Builder webClientBuilder;
    private final DirectServiceUrls directServiceUrls;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** Constructs the controller with a direct WebClient builder for fetching downstream specs. */
    public PerServiceDocsController(WebClient.Builder webClientBuilder, DirectServiceUrls directServiceUrls) {
        this.webClientBuilder = webClientBuilder;
        this.directServiceUrls = directServiceUrls;
    }

    /** Fetches and returns the OpenAPI spec for the specified service, rewriting server URLs to route through the gateway. */
    @GetMapping(value = "/v3/api-docs/{serviceId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ResponseEntity<String>> perServiceDocs(@PathVariable String serviceId) {
        String downstreamServiceId = SERVICE_MAP.get(serviceId);
        if (downstreamServiceId == null) {
            return Mono.just(ResponseEntity.notFound().<String>build());
        }

        return webClientBuilder.build()
                .get()
                // Eureka URI disabled: .uri("lb://" + downstreamServiceId + "/v3/api-docs")
                .uri(directServiceUrls.baseUrl(downstreamServiceId) + "/v3/api-docs")
                .retrieve()
                .bodyToMono(String.class)
                .timeout(FETCH_TIMEOUT)
                .map(this::rewriteServerUrl)
                .map(body -> ResponseEntity.ok()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body))
                .onErrorResume(ex -> {
                    log.warn("API docs unavailable for {} ({}): {}", serviceId, downstreamServiceId, ex.getMessage());
                    return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).<String>build());
                });
    }

    /** Rewrites the servers array in a service's OpenAPI JSON spec to point Swagger UI requests through the gateway. */
    @SuppressWarnings("unchecked")
    private String rewriteServerUrl(String specJson) {
        try {
            Map<String, Object> spec = objectMapper.readValue(specJson, new TypeReference<>() {});
            // Force all requests through the gateway so Swagger UI's "Try it out" works
            spec.put("servers", List.of(Map.of("url", "/", "description", "API Gateway")));
            return objectMapper.writeValueAsString(spec);
        } catch (Exception ex) {
            log.warn("Could not rewrite servers in spec JSON: {}", ex.getMessage());
            return specJson;
        }
    }
}
