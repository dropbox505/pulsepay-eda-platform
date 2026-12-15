package com.pulsepay.gateway.controller;

import com.pulsepay.gateway.service.OpenApiAggregatorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * REST controller that serves the aggregated OpenAPI spec, the HTML Swagger UI portal, and cache-refresh endpoint for the API Gateway.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class DocumentationController {

    private final OpenApiAggregatorService aggregatorService;

    /** Aggregated OpenAPI JSON spec consumed by Swagger UI. */
    @GetMapping(value = "/v3/api-docs", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ResponseEntity<Map<String, Object>>> aggregatedApiDocs() {
        return aggregatorService.getAggregatedSpec()
                .map(spec -> ResponseEntity.ok()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(spec))
                .onErrorResume(ex -> {
                    log.error("Error serving aggregated API docs: {}", ex.getMessage());
                    return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                            .body(Map.of("error", "API documentation temporarily unavailable")));
                });
    }

    /** HTML documentation portal — embeds Swagger UI pointed at the aggregated spec. */
    @GetMapping(value = "/docs", produces = MediaType.TEXT_HTML_VALUE)
    public Mono<ResponseEntity<String>> docsPortal() {
        return Mono.just(ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(buildPortalHtml()));
    }

    /** Swagger UI config — single page, all services combined. */
    @GetMapping(value = "/v3/api-docs/swagger-config", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ResponseEntity<Map<String, Object>>> swaggerConfig() {
        return Mono.just(ResponseEntity.ok(Map.of(
                "url", "/v3/api-docs",
                "validatorUrl", "",
                "deepLinking", true,
                "displayRequestDuration", true,
                "tryItOutEnabled", true,
                "filter", true,
                "tagsSorter", "alpha",
                "operationsSorter", "alpha",
                "docExpansion", "none"
        )));
    }

    /** Force refresh the aggregated spec cache (call after a service deployment). */
    @PostMapping("/v3/api-docs/refresh")
    public Mono<ResponseEntity<Map<String, Object>>> refreshCache() {
        aggregatorService.invalidateCache();
        log.info("API docs cache refresh triggered via endpoint");
        return Mono.just(ResponseEntity.ok(Map.of(
                "message", "OpenAPI spec cache invalidated — next request will re-fetch from all services"
        )));
    }

    // -------------------------------------------------------------------------
    // Portal HTML
    // -------------------------------------------------------------------------

    /** Builds the dark-themed Swagger UI HTML page that points to the aggregated OpenAPI spec. */
    private String buildPortalHtml() {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8"/>
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>PulsePay API Portal</title>
                  <link rel="stylesheet" href="/webjars/swagger-ui/swagger-ui.css"/>
                  <style>
                    * { box-sizing: border-box; margin: 0; padding: 0; }
                    body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
                           background: #0f172a; color: #e2e8f0; }

                    /* ---- Header ---- */
                    .portal-header {
                      background: linear-gradient(135deg, #1e3a5f 0%, #0f172a 100%);
                      border-bottom: 1px solid #1e40af;
                      padding: 20px 32px;
                      display: flex; align-items: center; justify-content: space-between;
                    }
                    .portal-header .brand { display: flex; align-items: center; gap: 12px; }
                    .portal-header .brand-icon {
                      width: 40px; height: 40px; background: #1d4ed8;
                      border-radius: 10px; display: flex; align-items: center;
                      justify-content: center; font-size: 20px;
                    }
                    .portal-header h1 { font-size: 1.3rem; font-weight: 700; color: #f1f5f9; }
                    .portal-header p { font-size: 0.75rem; color: #94a3b8; margin-top: 2px; }
                    .badge {
                      background: #1e3a5f; border: 1px solid #1d4ed8;
                      color: #93c5fd; padding: 4px 10px; border-radius: 999px;
                      font-size: 0.7rem; font-weight: 600;
                    }

                    /* ---- Service pills ---- */
                    .services-bar {
                      background: #0f172a; border-bottom: 1px solid #1e293b;
                      padding: 12px 32px; display: flex; gap: 8px; flex-wrap: wrap;
                    }
                    .service-pill {
                      background: #1e293b; border: 1px solid #334155;
                      color: #cbd5e1; padding: 4px 12px; border-radius: 999px;
                      font-size: 0.72rem; cursor: default;
                    }
                    .service-pill span { color: #22c55e; margin-right: 4px; }

                    /* ---- Auth guide ---- */
                    .auth-banner {
                      background: #0c1a2e; border: 1px solid #1d4ed8;
                      border-left: 4px solid #3b82f6; margin: 16px 32px;
                      padding: 12px 16px; border-radius: 6px; font-size: 0.82rem;
                    }
                    .auth-banner strong { color: #93c5fd; }
                    .auth-banner code {
                      background: #1e293b; padding: 2px 6px; border-radius: 4px;
                      color: #86efac; font-size: 0.8rem;
                    }

                    /* ---- Swagger UI overrides ---- */
                    #swagger-ui { padding: 0 16px 40px; }
                    .swagger-ui .topbar { display: none; }
                    .swagger-ui .info { margin: 20px 0 10px; }
                    .swagger-ui .info .title { color: #f1f5f9; }
                    .swagger-ui .info p,
                    .swagger-ui .info table { color: #cbd5e1; }
                    .swagger-ui .scheme-container { background: #1e293b; padding: 10px 20px; }
                    .swagger-ui .opblock-tag { color: #93c5fd; border-bottom-color: #1e293b; }
                    .swagger-ui .opblock .opblock-summary { border-color: #334155; }
                    .swagger-ui section.models { background: #1e293b; }
                    .swagger-ui .model-container { background: #0f172a; }
                    .swagger-ui .btn { border-radius: 4px; }
                    .swagger-ui select { background: #1e293b; color: #e2e8f0; border-color: #334155; }
                    .swagger-ui input[type=text], .swagger-ui textarea {
                      background: #1e293b; color: #e2e8f0; border-color: #334155;
                    }
                  </style>
                </head>
                <body>

                  <div class="portal-header">
                    <div class="brand">
                      <div class="brand-icon">&#x1F3E6;</div>
                      <div>
                        <h1>PulsePay API Portal</h1>
                        <p>Unified documentation for all banking microservices</p>
                      </div>
                    </div>
                    <span class="badge">v1.0.0</span>
                  </div>

                  <div class="services-bar">
                    <div class="service-pill"><span>&#x25CF;</span>Account Service</div>
                    <div class="service-pill"><span>&#x25CF;</span>KYC Service</div>
                    <div class="service-pill"><span>&#x25CF;</span>Fraud Detection</div>
                    <div class="service-pill"><span>&#x25CF;</span>Notification Service</div>
                    <div class="service-pill"><span>&#x25CF;</span>Audit Service</div>
                    <div class="service-pill"><span>&#x25CF;</span>Analytics Service</div>
                    <div class="service-pill"><span>&#x25CF;</span>Transaction Service</div>
                    <div class="service-pill"><span>&#x25CF;</span>User Service</div>
                  </div>

                  <div class="auth-banner">
                    <strong>Authentication:</strong>
                    Call <code>POST /api/v1/auth/login</code> to get a JWT, then click
                    <strong>Authorize</strong> above and enter <code>Bearer &lt;token&gt;</code>.
                    All endpoints requiring authentication are marked with a lock icon.
                  </div>

                  <div id="swagger-ui"></div>

                  <script src="/webjars/swagger-ui/swagger-ui-bundle.js"></script>
                  <script src="/webjars/swagger-ui/swagger-ui-standalone-preset.js"></script>
                  <script>
                    window.onload = function() {
                      SwaggerUIBundle({
                        url: "/v3/api-docs",
                        dom_id: "#swagger-ui",
                        presets: [SwaggerUIBundle.presets.apis, SwaggerUIStandalonePreset],
                        plugins: [SwaggerUIBundle.plugins.DownloadUrl],
                        layout: "StandaloneLayout",
                        deepLinking: true,
                        displayRequestDuration: true,
                        tryItOutEnabled: true,
                        persistAuthorization: true,
                        tagsSorter: "alpha",
                        operationsSorter: "alpha",
                        docExpansion: "none",
                        filter: true,
                        requestInterceptor: function(request) {
                          var token = localStorage.getItem('eda_auth_token');
                          if (token && !request.headers['Authorization']) {
                            request.headers['Authorization'] = 'Bearer ' + token;
                          }
                          return request;
                        }
                      });
                    };
                  </script>
                </body>
                </html>
                """;
    }
}
