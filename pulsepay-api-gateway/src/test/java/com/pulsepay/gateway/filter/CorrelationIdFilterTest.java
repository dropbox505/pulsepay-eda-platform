package com.pulsepay.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();
    private final GatewayFilterChain chain = exchange -> Mono.empty();

    @Test
    void filter_no_existing_correlation_id_generates_new() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/test").build();
        ServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        String correlationId = exchange.getResponse().getHeaders().getFirst("X-Correlation-Id");
        assertThat(correlationId).isNotNull().isNotBlank();
        assertThat(correlationId).matches("[0-9a-fA-F-]{36}");
    }

    @Test
    void filter_existing_correlation_id_propagates_it() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/test")
                .header("X-Correlation-Id", "existing-correlation-id")
                .build();
        ServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        String correlationId = exchange.getResponse().getHeaders().getFirst("X-Correlation-Id");
        assertThat(correlationId).isEqualTo("existing-correlation-id");
    }

    @Test
    void getOrder_returns_highest_precedence() {
        assertThat(filter.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    }
}
