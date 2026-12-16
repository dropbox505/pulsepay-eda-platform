package com.pulsepay.gateway.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.UUID;

/**
 * WebFilter that validates JWT Bearer tokens, checks the Redis blacklist, and injects user identity headers for downstream services.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter implements WebFilter {

    private static final String BEARER_PREFIX     = "Bearer ";
    private static final String BLACKLIST_PREFIX   = "token:blacklist:";
    private static final String HEADER_USER_ID     = "X-User-Id";
    private static final String HEADER_USER_ROLE   = "X-User-Role";
    private static final String HEADER_CORRELATION_ID = "X-Correlation-Id";

    private final JwtTokenProvider jwtTokenProvider;
    private final ReactiveStringRedisTemplate redisTemplate;

    /** Extracts the Bearer token, validates it, checks the blacklist, and either proceeds or returns 401. */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String authHeader = exchange.getRequest()
                .getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            return chain.filter(exchange);
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();

        if (!jwtTokenProvider.validateToken(token)) {
            log.warn("Invalid JWT token for path: {}", exchange.getRequest().getPath());
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String jti = jwtTokenProvider.extractJti(token);
        if (jti != null && !jti.isBlank()) {
            return redisTemplate.hasKey(BLACKLIST_PREFIX + jti)
                    .flatMap(blacklisted -> {
                        if (Boolean.TRUE.equals(blacklisted)) {
                            log.warn("Blacklisted JWT jti={} rejected for path: {}", jti,
                                    exchange.getRequest().getPath());
                            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                            return exchange.getResponse().setComplete();
                        }
                        return authenticate(token, exchange, chain);
                    })
                    .onErrorResume(ex -> {
                        log.error("Redis blacklist check unavailable: {}", ex.getMessage());
                        exchange.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
                        exchange.getResponse().getHeaders().set("Retry-After", "5");
                        return exchange.getResponse().setComplete();
                    });
        }

        return authenticate(token, exchange, chain);
    }

    /** Extracts user claims from the token, mutates the request with identity headers, and sets the security context. */
    private Mono<Void> authenticate(String token, ServerWebExchange exchange, WebFilterChain chain) {
        try {
            String userId   = jwtTokenProvider.extractUserId(token);
            String username = jwtTokenProvider.extractUsername(token);
            List<String> roles = jwtTokenProvider.extractRoles(token);

            List<SimpleGrantedAuthority> authorities = roles.stream()
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(username, null, authorities);

            String correlationId = exchange.getRequest()
                    .getHeaders()
                    .getFirst(HEADER_CORRELATION_ID);
            if (correlationId == null) {
                correlationId = UUID.randomUUID().toString();
            }

            String rolesHeader = String.join(",", roles);

            ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                    .headers(headers -> {
                        headers.remove(HEADER_USER_ID);
                        headers.remove(HEADER_USER_ROLE);
                        headers.remove("X-Forwarded-For");
                        headers.remove("X-Real-IP");
                    })
                    .header(HEADER_USER_ID, userId)
                    .header(HEADER_USER_ROLE, rolesHeader)
                    .header(HEADER_CORRELATION_ID, correlationId)
                    .build();

            ServerWebExchange mutatedExchange = exchange.mutate()
                    .request(mutatedRequest)
                    .build();

            log.debug("JWT authenticated user '{}' with roles {} for path '{}'",
                    username, roles, exchange.getRequest().getPath());

            return chain.filter(mutatedExchange)
                    .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication));

        } catch (Exception ex) {
            log.error("Error processing JWT token: {}", ex.getMessage());
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
    }
}
