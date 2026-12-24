package com.pulsepay.gateway.controller;

import com.pulsepay.gateway.config.DirectServiceUrls;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Reverse proxy controller that forwards all {@code /api/v1/auth/**} requests to the account service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@RestController
public class AuthProxyController {

    // private static final String ACCOUNT_SERVICE = "lb://pulsepay-account-service";
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    private final WebClient.Builder webClientBuilder;
    private final DirectServiceUrls directServiceUrls;

    /** Constructs the AuthProxyController with a direct WebClient builder. */
    public AuthProxyController(WebClient.Builder webClientBuilder, DirectServiceUrls directServiceUrls) {
        this.webClientBuilder = webClientBuilder;
        this.directServiceUrls = directServiceUrls;
    }

    @RequestMapping(
            value = "/api/v1/auth/**",
            method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT,
                      RequestMethod.DELETE, RequestMethod.PATCH}
    )
    /** Proxies the incoming auth request with its body and content type to the account service and returns the response. */
    public Mono<ResponseEntity<String>> proxyAuth(ServerWebExchange exchange) {
        String path = exchange.getRequest().getPath().pathWithinApplication().value();
        HttpMethod method = exchange.getRequest().getMethod();
        MediaType contentType = exchange.getRequest().getHeaders().getContentType();
        String accountServiceUrl = directServiceUrls.baseUrl("pulsepay-account-service");

        log.debug("Auth proxy: {} {}", method, path);

        return DataBufferUtils.join(exchange.getRequest().getBody())
                .map(buf -> {
                    byte[] bytes = new byte[buf.readableByteCount()];
                    buf.read(bytes);
                    DataBufferUtils.release(buf);
                    return new String(bytes, StandardCharsets.UTF_8);
                })
                .defaultIfEmpty("")
                .flatMap(bodyStr -> {
                    WebClient.RequestHeadersSpec<?> headersSpec;

                    if (!bodyStr.isEmpty()) {
                        WebClient.RequestBodySpec spec = webClientBuilder.build()
                                .method(method)
                                // Eureka URI disabled: .uri(ACCOUNT_SERVICE + path)
                                .uri(accountServiceUrl + path);
                        if (contentType != null) {
                            spec = spec.contentType(contentType);
                        }
                        headersSpec = spec.bodyValue(bodyStr);
                    } else {
                        headersSpec = webClientBuilder.build()
                                .method(method)
                                // Eureka URI disabled: .uri(ACCOUNT_SERVICE + path)
                                .uri(accountServiceUrl + path);
                    }

                    return headersSpec
                            .exchangeToMono(response ->
                                    response.bodyToMono(String.class)
                                            .defaultIfEmpty("")
                                            .map(body -> ResponseEntity
                                                    .status(response.statusCode())
                                                    .contentType(MediaType.APPLICATION_JSON)
                                                    .body(body))
                            );
                })
                .timeout(TIMEOUT)
                .onErrorResume(ex -> {
                    log.warn("Auth proxy error for {} {}: {}", method, path, ex.getMessage());
                    return Mono.just(ResponseEntity
                            .status(HttpStatus.SERVICE_UNAVAILABLE)
                            .<String>body("{\"error\":\"Auth service temporarily unavailable\"}"));
                });
    }
}
