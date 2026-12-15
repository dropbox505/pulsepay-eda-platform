package com.pulsepay.gateway.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * REST controller that serves the per-service tabbed Swagger UI portal at {@code /v3/api-docs/portal}.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
public class SwaggerPortalController {

    /** Returns the HTML page for the per-service Swagger UI portal with service-switching tabs. */
    @GetMapping(value = "/v3/api-docs/portal", produces = MediaType.TEXT_HTML_VALUE)
    public Mono<ResponseEntity<String>> swaggerPortal() {
        return Mono.just(ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(buildHtml()));
    }

    /** Builds the HTML string for the per-service tabbed Swagger UI portal with service tab switching logic. */
    private String buildHtml() {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8"/>
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>PulsePay API Portal</title>
                  <link rel="stylesheet" href="/webjars/swagger-ui/swagger-ui.css"/>
                  <style>
                    *, *::before, *::after { box-sizing: border-box; }
                    body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: #f1f5f9; }

                    /* ── Header ─────────────────────────────────── */
                    .header {
                      background: linear-gradient(135deg, #1e40af 0%, #0f172a 100%);
                      padding: 16px 32px;
                      display: flex; align-items: center; justify-content: space-between;
                      box-shadow: 0 2px 8px rgba(0,0,0,.4);
                    }
                    .header-brand { display: flex; align-items: center; gap: 12px; }
                    .header-icon {
                      width: 38px; height: 38px; background: #2563eb;
                      border-radius: 10px; display: flex; align-items: center;
                      justify-content: center; font-size: 20px; flex-shrink: 0;
                    }
                    .header-title { color: #f8fafc; font-size: 1.1rem; font-weight: 700; margin: 0; line-height: 1.2; }
                    .header-sub   { color: #93c5fd; font-size: 0.72rem; margin: 0; }
                    .header-badges { display: flex; gap: 8px; align-items: center; }
                    .badge {
                      padding: 3px 10px; border-radius: 999px; font-size: 0.68rem; font-weight: 600;
                      border: 1px solid;
                    }
                    .badge-blue  { background: #1e3a8a; border-color: #3b82f6; color: #93c5fd; }
                    .badge-green { background: #14532d; border-color: #22c55e; color: #86efac; }

                    /* ── Service Tabs ────────────────────────────── */
                    .tab-bar {
                      background: #fff;
                      border-bottom: 1px solid #e2e8f0;
                      padding: 0 24px;
                      display: flex; gap: 2px; overflow-x: auto;
                      scrollbar-width: none;
                    }
                    .tab-bar::-webkit-scrollbar { display: none; }
                    .tab {
                      display: flex; align-items: center; gap: 7px;
                      padding: 12px 16px;
                      cursor: pointer; white-space: nowrap;
                      border-bottom: 3px solid transparent;
                      color: #64748b; font-size: 0.82rem; font-weight: 500;
                      transition: color .15s, border-color .15s;
                      user-select: none;
                    }
                    .tab:hover { color: #1e40af; }
                    .tab.active { color: #1e40af; border-bottom-color: #2563eb; }
                    .tab-dot {
                      width: 8px; height: 8px; border-radius: 50%; flex-shrink: 0;
                    }

                    /* ── Auth hint ───────────────────────────────── */
                    .auth-hint {
                      margin: 14px 32px 0;
                      padding: 10px 16px;
                      background: #eff6ff; border: 1px solid #bfdbfe;
                      border-left: 4px solid #3b82f6; border-radius: 6px;
                      font-size: 0.8rem; color: #1e40af;
                      display: flex; align-items: center; gap: 8px;
                    }
                    .auth-hint code {
                      background: #dbeafe; padding: 2px 6px; border-radius: 4px;
                      font-size: 0.75rem; color: #1d4ed8;
                    }

                    /* ── Swagger UI overrides ────────────────────── */
                    #swagger-ui { padding: 0 16px 48px; }
                    .swagger-ui .topbar            { display: none; }
                    .swagger-ui .info              { margin-top: 16px; }
                    .swagger-ui .info .title       { font-size: 1.4rem; }
                    .swagger-ui .scheme-container  { background: #f8fafc; padding: 10px 20px; border-radius: 6px; }
                    .swagger-ui .opblock-tag       { font-size: 0.95rem; }
                    .swagger-ui .btn               { border-radius: 5px; }
                  </style>
                </head>
                <body>

                  <!-- Header -->
                  <div class="header">
                    <div class="header-brand">
                      <div class="header-icon">&#x1F3E6;</div>
                      <div>
                        <p class="header-title">PulsePay API Portal</p>
                        <p class="header-sub">Unified documentation for all PulsePay microservices</p>
                      </div>
                    </div>
                    <div class="header-badges">
                      <span class="badge badge-green">&#x25CF; Live</span>
                      <span class="badge badge-blue">v1.0.0</span>
                    </div>
                  </div>

                  <!-- Service Tabs -->
                  <div class="tab-bar" id="tabBar">
                    <div class="tab active" data-url="/v3/api-docs/account"       onclick="switchTab(this)"><span class="tab-dot" style="background:#3b82f6"></span>Account</div>
                    <div class="tab"        data-url="/v3/api-docs/kyc"           onclick="switchTab(this)"><span class="tab-dot" style="background:#10b981"></span>KYC</div>
                    <div class="tab"        data-url="/v3/api-docs/transaction"   onclick="switchTab(this)"><span class="tab-dot" style="background:#8b5cf6"></span>Transaction</div>
                    <div class="tab"        data-url="/v3/api-docs/fraud"         onclick="switchTab(this)"><span class="tab-dot" style="background:#ef4444"></span>Fraud Detection</div>
                    <div class="tab"        data-url="/v3/api-docs/notification"  onclick="switchTab(this)"><span class="tab-dot" style="background:#f59e0b"></span>Notification</div>
                    <div class="tab"        data-url="/v3/api-docs/audit"         onclick="switchTab(this)"><span class="tab-dot" style="background:#06b6d4"></span>Audit</div>
                    <div class="tab"        data-url="/v3/api-docs/analytics"     onclick="switchTab(this)"><span class="tab-dot" style="background:#f97316"></span>Analytics</div>
                    <div class="tab"        data-url="/v3/api-docs/user"          onclick="switchTab(this)"><span class="tab-dot" style="background:#ec4899"></span>User Auth</div>
                  </div>

                  <!-- Auth hint -->
                  <div class="auth-hint">
                    &#x1F511; Authenticate: call <code>POST /api/v1/auth/login</code> to get a JWT, then click <strong>Authorize</strong> and enter <code>Bearer &lt;token&gt;</code>.
                  </div>

                  <!-- Swagger UI -->
                  <div id="swagger-ui"></div>

                  <script src="/webjars/swagger-ui/swagger-ui-bundle.js"></script>
                  <script src="/webjars/swagger-ui/swagger-ui-standalone-preset.js"></script>
                  <script>
                    var ui;

                    function switchTab(el) {
                      document.querySelectorAll('#tabBar .tab').forEach(function(t) { t.classList.remove('active'); });
                      el.classList.add('active');
                      var url = el.getAttribute('data-url');
                      if (ui) {
                        ui.specActions.updateUrl(url);
                        ui.specActions.download(url);
                      }
                    }

                    window.onload = function () {
                      ui = SwaggerUIBundle({
                        url: "/v3/api-docs/account",
                        dom_id: "#swagger-ui",
                        presets: [SwaggerUIBundle.presets.apis, SwaggerUIStandalonePreset],
                        plugins: [SwaggerUIBundle.plugins.DownloadUrl],
                        layout: "StandaloneLayout",
                        deepLinking: false,
                        displayRequestDuration: true,
                        tryItOutEnabled: false,
                        persistAuthorization: true,
                        tagsSorter: "alpha",
                        operationsSorter: "alpha",
                        docExpansion: "none",
                        filter: true
                      });
                    };
                  </script>
                </body>
                </html>
                """;
    }
}
