package com.pulsepay.gateway.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;

/**
 * Circuit-breaker fallback controller that returns structured 503 responses when downstream services are unavailable.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    /** Returns a 503 fallback response when the account service circuit breaker is open. */
    @RequestMapping(value = "/account", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH})
    public Mono<ResponseEntity<Map<String, Object>>> accountFallback(ServerWebExchange exchange) {
        return buildFallback(exchange, "account-service",
                "Account service is temporarily unavailable. Please try again shortly.");
    }

    /** Returns a 503 fallback response when the KYC service circuit breaker is open. */
    @RequestMapping(value = "/kyc", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH})
    public Mono<ResponseEntity<Map<String, Object>>> kycFallback(ServerWebExchange exchange) {
        return buildFallback(exchange, "kyc-service",
                "KYC service is temporarily unavailable. Please try again shortly.");
    }

    /** Returns a 503 fallback response when the fraud detection service circuit breaker is open. */
    @RequestMapping(value = "/fraud", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH})
    public Mono<ResponseEntity<Map<String, Object>>> fraudFallback(ServerWebExchange exchange) {
        return buildFallback(exchange, "fraud-service",
                "Fraud detection service is temporarily unavailable. Transaction processing is paused.");
    }

    /** Returns a 503 fallback response when the notification service circuit breaker is open. */
    @RequestMapping(value = "/notification", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH})
    public Mono<ResponseEntity<Map<String, Object>>> notificationFallback(ServerWebExchange exchange) {
        return buildFallback(exchange, "notification-service",
                "Notification service is temporarily unavailable. Notifications will be delivered when service recovers.");
    }

    /** Returns a 503 fallback response when the audit service circuit breaker is open. */
    @RequestMapping(value = "/audit", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH})
    public Mono<ResponseEntity<Map<String, Object>>> auditFallback(ServerWebExchange exchange) {
        return buildFallback(exchange, "audit-service",
                "Audit service is temporarily unavailable. All transactions are still being recorded.");
    }

    /** Returns a 503 fallback response when the analytics service circuit breaker is open. */
    @RequestMapping(value = "/analytics", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH})
    public Mono<ResponseEntity<Map<String, Object>>> analyticsFallback(ServerWebExchange exchange) {
        return buildFallback(exchange, "analytics-service",
                "Analytics service is temporarily unavailable. Please try again later.");
    }

    /** Returns a 503 fallback response when the transaction service circuit breaker is open. */
    @RequestMapping(value = "/transaction", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH})
    public Mono<ResponseEntity<Map<String, Object>>> transactionFallback(ServerWebExchange exchange) {
        return buildFallback(exchange, "transaction-service",
                "Transaction service is temporarily unavailable. Please retry shortly; your request has not been processed.");
    }

    /** Returns a 503 fallback response when the user service circuit breaker is open. */
    @RequestMapping(value = "/user", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH})
    public Mono<ResponseEntity<Map<String, Object>>> userFallback(ServerWebExchange exchange) {
        return buildFallback(exchange, "user-service",
                "User service is temporarily unavailable. Please try again shortly.");
    }

    // -------------------------------------------------------------------------
    // Internal helper
    // -------------------------------------------------------------------------

    /** Builds a structured 503 JSON response body including service name, message, timestamp, and correlation ID. */
    private Mono<ResponseEntity<Map<String, Object>>> buildFallback(
            ServerWebExchange exchange,
            String serviceName,
            String message) {

        String correlationId = exchange.getRequest()
                .getHeaders()
                .getFirst("X-Correlation-Id");

        log.warn("Circuit breaker fallback triggered for service '{}', correlationId={}",
                serviceName, correlationId);

        Map<String, Object> body = Map.of(
                "status", HttpStatus.SERVICE_UNAVAILABLE.value(),
                "error", "SERVICE_UNAVAILABLE",
                "message", message,
                "service", serviceName,
                "timestamp", Instant.now().toString(),
                "correlationId", correlationId != null ? correlationId : "unknown"
        );

        return Mono.just(ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(body));
    }
}
