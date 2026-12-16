package com.pulsepay.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;

/**
 * Redis-backed fixed-window rate limiter that enforces per-IP limits for public endpoints and per-user limits for authenticated endpoints.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Component
public class RateLimitingFilter implements GlobalFilter, Ordered {

    private static final int PUBLIC_LIMIT = 100;
    private static final int AUTHENTICATED_LIMIT = 1000;
    private static final Duration WINDOW_DURATION = Duration.ofMinutes(1);

    private static final String HEADER_USER_ID = "X-User-Id";
    private static final String HEADER_RATELIMIT_LIMIT = "X-RateLimit-Limit";
    private static final String HEADER_RATELIMIT_REMAINING = "X-RateLimit-Remaining";
    private static final String HEADER_RATELIMIT_RESET = "X-RateLimit-Reset";
    private static final String HEADER_RETRY_AFTER = "Retry-After";

    private final ReactiveStringRedisTemplate redisTemplate;

    /** Constructs the rate limiting filter with the reactive Redis template for counter management. */
    public RateLimitingFilter(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /** Returns order after correlation ID and logging filters but before gateway routing. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    /** Increments the Redis rate counter and rejects requests exceeding the limit with a 429 response. */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String userId = exchange.getRequest().getHeaders().getFirst(HEADER_USER_ID);
        boolean isAuthenticated = userId != null && !userId.isBlank();

        int limit = isAuthenticated ? AUTHENTICATED_LIMIT : PUBLIC_LIMIT;
        String identifier = isAuthenticated ? userId : resolveClientIp(exchange);
        String type = isAuthenticated ? "user" : "ip";

        // Minute bucket key ensures counter resets every 60 seconds
        long minuteBucket = Instant.now().getEpochSecond() / 60;
        String redisKey = String.format("rate_limit:%s:%s:%d", type, identifier, minuteBucket);

        return redisTemplate.opsForValue()
                .increment(redisKey)
                .flatMap(currentCount -> {
                    // On first request in this window, set the TTL
                    if (currentCount == 1) {
                        return redisTemplate.expire(redisKey, WINDOW_DURATION)
                                .thenReturn(currentCount);
                    }
                    return Mono.just(currentCount);
                })
                .flatMap(currentCount -> {
                    long remaining = Math.max(0, limit - currentCount);
                    long resetEpochSeconds = (minuteBucket + 1) * 60;

                    // Set informational rate-limit headers on the response
                    exchange.getResponse().getHeaders()
                            .add(HEADER_RATELIMIT_LIMIT, String.valueOf(limit));
                    exchange.getResponse().getHeaders()
                            .add(HEADER_RATELIMIT_REMAINING, String.valueOf(remaining));
                    exchange.getResponse().getHeaders()
                            .add(HEADER_RATELIMIT_RESET, String.valueOf(resetEpochSeconds));

                    if (currentCount > limit) {
                        long retryAfter = resetEpochSeconds - Instant.now().getEpochSecond();
                        log.warn("Rate limit exceeded for {} '{}': {}/{} requests in current window",
                                type, identifier, currentCount, limit);

                        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                        exchange.getResponse().getHeaders()
                                .add(HEADER_RETRY_AFTER, String.valueOf(Math.max(1, retryAfter)));
                        return exchange.getResponse().setComplete();
                    }

                    return chain.filter(exchange);
                })
                .onErrorResume(ex -> {
                    log.error("Redis rate limiting unavailable: {}", ex.getMessage());
                    exchange.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
                    exchange.getResponse().getHeaders().set("Retry-After", "5");
                    return exchange.getResponse().setComplete();
                });
    }

    /** Resolves the client IP from X-Forwarded-For header or falls back to the direct remote address. */
    private String resolveClientIp(ServerWebExchange exchange) {
        String forwardedFor = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        if (exchange.getRequest().getRemoteAddress() != null) {
            return exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
        }
        return "unknown";
    }
}
