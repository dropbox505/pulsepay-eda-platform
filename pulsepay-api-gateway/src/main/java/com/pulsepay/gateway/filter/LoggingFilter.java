package com.pulsepay.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * Global gateway filter that logs structured request and response information with method, path, status, and duration.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Component
public class LoggingFilter implements GlobalFilter, Ordered {

    /** Returns order just after CorrelationIdFilter so the correlation ID is already available. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }

    /** Logs inbound request details and outbound response status and duration at the appropriate log level. */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        String correlationId = request.getHeaders()
                .getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER);
        String method = request.getMethod().name();
        String path = request.getURI().getPath();
        String remoteAddr = resolveRemoteAddress(request);

        long startTime = System.currentTimeMillis();

        log.info("[IN]  correlationId={} method={} path={} remoteAddr={}",
                correlationId, method, path, remoteAddr);

        return chain.filter(exchange)
                .doFinally(signalType -> {
                    long duration = System.currentTimeMillis() - startTime;
                    ServerHttpResponse response = exchange.getResponse();
                    int statusCode = response.getStatusCode() != null
                            ? response.getStatusCode().value()
                            : 0;

                    if (statusCode >= 500) {
                        log.error("[OUT] correlationId={} method={} path={} status={} duration={}ms",
                                correlationId, method, path, statusCode, duration);
                    } else if (statusCode >= 400) {
                        log.warn("[OUT] correlationId={} method={} path={} status={} duration={}ms",
                                correlationId, method, path, statusCode, duration);
                    } else {
                        log.info("[OUT] correlationId={} method={} path={} status={} duration={}ms",
                                correlationId, method, path, statusCode, duration);
                    }
                });
    }

    /** Resolves the client IP address from X-Forwarded-For header or falls back to the direct remote address. */
    private String resolveRemoteAddress(ServerHttpRequest request) {
        // Check X-Forwarded-For first (set by load balancer / ingress)
        String forwardedFor = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            // May contain comma-separated list; first entry is the original client IP
            return forwardedFor.split(",")[0].trim();
        }
        if (request.getRemoteAddress() != null) {
            return request.getRemoteAddress().getAddress().getHostAddress();
        }
        return "unknown";
    }
}
