package com.pulsepay.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import reactor.core.publisher.Mono;

/**
 * High-priority security configuration that permits unauthenticated access to all {@code /api/v1/{service}/welcome} endpoints.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class WelcomePublicSecurityConfig {

    /** Defines a security filter chain at order 1 that allows public access to welcome endpoint paths. */
    @Bean
    @Order(1)
    public SecurityWebFilterChain welcomeSecurityFilterChain(ServerHttpSecurity http) {
        return http
                .securityMatcher(exchange -> {
                    String path = exchange.getRequest().getPath().value();
                    boolean match = path.matches("/api/v1/[^/]+/welcome");
                    return match
                            ? ServerWebExchangeMatcher.MatchResult.match()
                            : ServerWebExchangeMatcher.MatchResult.notMatch();
                })
                .authorizeExchange(exchanges -> exchanges.anyExchange().permitAll())
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .build();
    }
}
