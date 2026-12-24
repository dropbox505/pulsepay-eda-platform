package com.pulsepay.gateway.service;

import com.pulsepay.gateway.config.DirectServiceUrls;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.*;

/**
 * Service that fetches OpenAPI specs from all downstream services via direct URLs, merges them into a unified spec, and caches the result for 5 minutes.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
public class OpenApiAggregatorService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private static final Duration FETCH_TIMEOUT = Duration.ofSeconds(5);

    private static final List<ServiceEntry> SERVICES = List.of(
            new ServiceEntry("pulsepay-account-service",      "Account Service"),
            new ServiceEntry("pulsepay-kyc-service",          "KYC Service"),
            new ServiceEntry("pulsepay-transaction-service",  "Transaction Service"),
            new ServiceEntry("pulsepay-fraud-service",        "Fraud Detection Service"),
            new ServiceEntry("pulsepay-notification-service", "Notification Service"),
            new ServiceEntry("pulsepay-audit-service",        "Audit Service"),
            new ServiceEntry("pulsepay-analytics-service",    "Analytics Service"),
            new ServiceEntry("pulsepay-user-service",          "User Service")
    );

    private final WebClient.Builder webClientBuilder;
    private final DirectServiceUrls directServiceUrls;

    // Cached merged spec — refreshes automatically via Mono.cache(Duration)
    private volatile Mono<Map<String, Object>> cachedSpec;

    /** Constructs the aggregator service with a direct WebClient builder for fetching downstream specs. */
    public OpenApiAggregatorService(WebClient.Builder webClientBuilder, DirectServiceUrls directServiceUrls) {
        this.webClientBuilder = webClientBuilder;
        this.directServiceUrls = directServiceUrls;
    }

    /** Returns the cached aggregated OpenAPI spec, building and caching it on the first call. */
    public Mono<Map<String, Object>> getAggregatedSpec() {
        if (cachedSpec == null) {
            synchronized (this) {
                if (cachedSpec == null) {
                    cachedSpec = buildAggregatedSpec().cache(CACHE_TTL);
                }
            }
        }
        return cachedSpec;
    }

    /** Force a cache refresh (called via actuator or on demand). */
    public synchronized void invalidateCache() {
        cachedSpec = null;
        log.info("OpenAPI aggregated spec cache invalidated");
    }

    // -------------------------------------------------------------------------
    // Internal
    // -------------------------------------------------------------------------

    /** Fetches specs from all configured services in parallel and merges them into a single OpenAPI document. */
    private Mono<Map<String, Object>> buildAggregatedSpec() {
        return Flux.fromIterable(SERVICES)
                .flatMap(this::fetchSpec)
                .collectList()
                .map(this::mergeSpecs)
                .doOnSuccess(spec -> log.info("OpenAPI spec aggregated from {} available services",
                        ((Map<?, ?>) spec.get("paths")).size()))
                .doOnError(ex -> log.error("Failed to build aggregated OpenAPI spec: {}", ex.getMessage()));
    }

    /** Fetches the OpenAPI spec from a single downstream service, returning empty on timeout or error. */
    @SuppressWarnings("unchecked")
    private Mono<Map<String, Object>> fetchSpec(ServiceEntry service) {
        return webClientBuilder.build()
                .get()
                // Eureka URI disabled: .uri("lb://" + service.serviceId() + "/v3/api-docs")
                .uri(directServiceUrls.baseUrl(service.serviceId()) + "/v3/api-docs")
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                .timeout(FETCH_TIMEOUT)
                .onErrorResume(ex -> {
                    log.warn("Could not fetch API docs from {} ({}): {}", service.serviceId(),
                            service.displayName(), ex.getMessage());
                    return Mono.empty();
                });
    }

    /** Merges paths, components, and tags from all individual service specs into a single unified OpenAPI document. */
    @SuppressWarnings("unchecked")
    private Map<String, Object> mergeSpecs(List<Map<String, Object>> specs) {
        Map<String, Object> allPaths            = new LinkedHashMap<>();
        Map<String, Object> allSchemas          = new LinkedHashMap<>();
        Map<String, Object> allResponses        = new LinkedHashMap<>();
        Map<String, Object> allParameters       = new LinkedHashMap<>();
        Map<String, Object> allSecuritySchemes  = new LinkedHashMap<>();
        List<Map<String, Object>> allTags       = new ArrayList<>();

        for (Map<String, Object> spec : specs) {
            // Paths
            Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
            if (paths != null) {
                allPaths.putAll(paths);
            }

            // Components
            Map<String, Object> components = (Map<String, Object>) spec.get("components");
            if (components != null) {
                merge(allSchemas,         components, "schemas");
                merge(allResponses,       components, "responses");
                merge(allParameters,      components, "parameters");
                merge(allSecuritySchemes, components, "securitySchemes");
            }

            // Tags — deduplicate by name
            List<Map<String, Object>> tags = (List<Map<String, Object>>) spec.get("tags");
            if (tags != null) {
                for (Map<String, Object> tag : tags) {
                    String tagName = (String) tag.get("name");
                    if (allTags.stream().noneMatch(t -> tagName.equals(t.get("name")))) {
                        allTags.add(tag);
                    }
                }
            }
        }

        // Always expose the JWT Bearer scheme so the UI "Authorize" button works
        allSecuritySchemes.put("bearerAuth", Map.of(
                "type", "http",
                "scheme", "bearer",
                "bearerFormat", "JWT",
                "description", "Enter the JWT token obtained from POST /api/v1/auth/login"
        ));

        Map<String, Object> mergedComponents = new LinkedHashMap<>();
        mergedComponents.put("schemas",         allSchemas);
        mergedComponents.put("securitySchemes", allSecuritySchemes);
        if (!allResponses.isEmpty())  mergedComponents.put("responses",  allResponses);
        if (!allParameters.isEmpty()) mergedComponents.put("parameters", allParameters);

        Map<String, Object> merged = new LinkedHashMap<>();
        merged.put("openapi",    "3.0.3");
        merged.put("info",       buildInfo());
        merged.put("servers",    buildServers());
        merged.put("security",   List.of(Map.of("bearerAuth", List.of())));
        merged.put("tags",       allTags);
        merged.put("paths",      allPaths);
        merged.put("components", mergedComponents);
        return merged;
    }

    /** Merges a named component section (e.g. schemas, responses) from a source spec into the target accumulator map. */
    @SuppressWarnings("unchecked")
    private void merge(Map<String, Object> target, Map<String, Object> components, String key) {
        Map<String, Object> section = (Map<String, Object>) components.get(key);
        if (section != null) {
            target.putAll(section);
        }
    }

    /** Builds the OpenAPI info object with title, version, description, contact, and license details. */
    private Map<String, Object> buildInfo() {
        return Map.of(
                "title",   "PulsePay Banking Platform — Unified API",
                "version", "1.0.0",
                "description", """
                        ## PulsePay Microservices API Gateway

                        This documentation aggregates all PulsePay microservice APIs into a single portal.

                        ### Services
                        | Service | Responsibility |
                        |---------|----------------|
                        | Account Service | Account lifecycle, authentication, balance management |
                        | KYC Service | Know-Your-Customer verification workflow |
                        | Fraud Detection | Real-time fraud scoring and risk assessment |
                        | Notification Service | Email / SMS / push notification dispatch |
                        | Audit Service | Immutable audit trail with integrity verification |
                        | Analytics Service | Transaction analytics and financial dashboards |

                        ### Authentication
                        1. Call `POST /api/v1/auth/login` with your credentials to receive a JWT.
                        2. Click **Authorize** and enter `Bearer <your-token>`.
                        3. All subsequent calls will include the token automatically.
                        """,
                "contact", Map.of(
                        "name", "PulsePay Platform Team",
                        "email", "platform@pulsepay.com"
                ),
                "license", Map.of("name", "Proprietary — PulsePay Internal Use Only")
        );
    }

    /** Builds the servers list pointing Swagger UI requests through the API Gateway root path. */
    private List<Map<String, Object>> buildServers() {
        return List.of(
                Map.of("url", "/", "description", "API Gateway (all environments)")
        );
    }

    private record ServiceEntry(String serviceId, String displayName) {}
}
