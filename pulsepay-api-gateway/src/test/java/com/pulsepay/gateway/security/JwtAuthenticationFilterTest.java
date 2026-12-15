package com.pulsepay.gateway.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Unit tests for JwtAuthenticationFilter.
 * Uses MockServerWebExchange (no Spring context required).
 */
@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private ReactiveStringRedisTemplate redisTemplate;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(jwtTokenProvider, redisTemplate);
    }

    // -------------------------------------------------------------------------
    // No Authorization header
    // -------------------------------------------------------------------------

    @Test
    void filter_noAuthHeader_proceedsWithoutAuthentication() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(any());
        verifyNoInteractions(jwtTokenProvider);
    }

    @Test
    void filter_authHeaderWithoutBearerPrefix_proceedsWithoutAuthentication() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(any());
        verifyNoInteractions(jwtTokenProvider);
    }

    // -------------------------------------------------------------------------
    // Invalid / expired token
    // -------------------------------------------------------------------------

    @Test
    void filter_invalidBearerToken_returns401() {
        when(jwtTokenProvider.validateToken("bad-token")).thenReturn(false);

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer bad-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any());
    }

    // -------------------------------------------------------------------------
    // Valid token, not blacklisted
    // -------------------------------------------------------------------------

    @Test
    void filter_validToken_notBlacklisted_chainProceeds() {
        when(jwtTokenProvider.validateToken("valid-token")).thenReturn(true);
        when(jwtTokenProvider.extractJti("valid-token")).thenReturn("jti-001");
        when(jwtTokenProvider.extractUserId("valid-token")).thenReturn("user-1");
        when(jwtTokenProvider.extractUsername("valid-token")).thenReturn("alice");
        when(jwtTokenProvider.extractRoles("valid-token")).thenReturn(List.of("USER"));
        when(redisTemplate.hasKey("token:blacklist:jti-001")).thenReturn(Mono.just(false));

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(any());
    }

    // -------------------------------------------------------------------------
    // Valid token, blacklisted
    // -------------------------------------------------------------------------

    @Test
    void filter_validToken_blacklisted_returns401() {
        when(jwtTokenProvider.validateToken("blacklisted-token")).thenReturn(true);
        when(jwtTokenProvider.extractJti("blacklisted-token")).thenReturn("jti-revoked");
        when(redisTemplate.hasKey("token:blacklist:jti-revoked")).thenReturn(Mono.just(true));

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer blacklisted-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any());
    }

    // -------------------------------------------------------------------------
    // Redis error — fail open
    // -------------------------------------------------------------------------

    @Test
    void filter_redisError_failOpen_chainProceeds() {
        when(jwtTokenProvider.validateToken("valid-token")).thenReturn(true);
        when(jwtTokenProvider.extractJti("valid-token")).thenReturn("jti-002");
        when(jwtTokenProvider.extractUserId("valid-token")).thenReturn("user-2");
        when(jwtTokenProvider.extractUsername("valid-token")).thenReturn("bob");
        when(jwtTokenProvider.extractRoles("valid-token")).thenReturn(List.of("USER"));
        when(redisTemplate.hasKey(anyString()))
                .thenReturn(Mono.error(new RuntimeException("Redis connection refused")));

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        // onErrorResume should catch the Redis error and proceed
        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(any());
    }

    // -------------------------------------------------------------------------
    // Valid token, null JTI — skips blacklist check
    // -------------------------------------------------------------------------

    @Test
    void filter_validToken_nullJti_skipsBlacklistCheck_chainProceeds() {
        when(jwtTokenProvider.validateToken("token-no-jti")).thenReturn(true);
        when(jwtTokenProvider.extractJti("token-no-jti")).thenReturn(null);
        when(jwtTokenProvider.extractUserId("token-no-jti")).thenReturn("user-3");
        when(jwtTokenProvider.extractUsername("token-no-jti")).thenReturn("carol");
        when(jwtTokenProvider.extractRoles("token-no-jti")).thenReturn(List.of("VIEWER"));

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer token-no-jti")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(any());
        // No Redis call because jti is null
        verifyNoInteractions(redisTemplate);
    }

    // -------------------------------------------------------------------------
    // X-Correlation-Id header propagation
    // -------------------------------------------------------------------------

    @Test
    void filter_validToken_addsUserIdAndRoleHeaders() {
        when(jwtTokenProvider.validateToken("valid-token")).thenReturn(true);
        when(jwtTokenProvider.extractJti("valid-token")).thenReturn("jti-003");
        when(jwtTokenProvider.extractUserId("valid-token")).thenReturn("user-99");
        when(jwtTokenProvider.extractUsername("valid-token")).thenReturn("dave");
        when(jwtTokenProvider.extractRoles("valid-token")).thenReturn(List.of("ADMIN"));
        when(redisTemplate.hasKey(anyString())).thenReturn(Mono.just(false));

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);
        ArgumentCaptor<ServerWebExchange> exchangeCaptor = ArgumentCaptor.forClass(ServerWebExchange.class);
        when(chain.filter(exchangeCaptor.capture())).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        ServerWebExchange capturedExchange = exchangeCaptor.getValue();
        assertThat(capturedExchange.getRequest().getHeaders().getFirst("X-User-Id")).isEqualTo("user-99");
        assertThat(capturedExchange.getRequest().getHeaders().getFirst("X-User-Role")).isEqualTo("ADMIN");
    }

    // -------------------------------------------------------------------------
    // Additional tests
    // -------------------------------------------------------------------------

    @Test
    void filter_emptyBearerToken_returns401() {
        // "Bearer " with nothing after the prefix → token is empty string
        when(jwtTokenProvider.validateToken("")).thenReturn(false);

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer ")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any());
    }

    @Test
    void filter_authHeaderWithLeadingSpace_proceedsWithoutAuthentication() {
        // " Bearer token" does not start with "Bearer " (note leading space) → skips JWT processing
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, " Bearer some-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(any());
        verifyNoInteractions(jwtTokenProvider);
    }

    @Test
    void filter_optionsRequest_noAuthHeader_proceedsWithoutAuthentication() {
        // CORS preflight (OPTIONS) with no auth header → chain continues
        MockServerHttpRequest request = MockServerHttpRequest.options("/api/v1/accounts")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(any());
        verifyNoInteractions(jwtTokenProvider);
    }

    @Test
    void filter_validToken_multipleRoles_allRolesJoinedInHeader() {
        when(jwtTokenProvider.validateToken("multi-role-token")).thenReturn(true);
        when(jwtTokenProvider.extractJti("multi-role-token")).thenReturn("jti-multi");
        when(jwtTokenProvider.extractUserId("multi-role-token")).thenReturn("user-multi");
        when(jwtTokenProvider.extractUsername("multi-role-token")).thenReturn("evan");
        when(jwtTokenProvider.extractRoles("multi-role-token")).thenReturn(List.of("USER", "ADMIN", "VIEWER"));
        when(redisTemplate.hasKey("token:blacklist:jti-multi")).thenReturn(Mono.just(false));

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer multi-role-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);
        ArgumentCaptor<ServerWebExchange> exchangeCaptor = ArgumentCaptor.forClass(ServerWebExchange.class);
        when(chain.filter(exchangeCaptor.capture())).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        String rolesHeader = exchangeCaptor.getValue().getRequest().getHeaders().getFirst("X-User-Role");
        assertThat(rolesHeader).contains("USER");
        assertThat(rolesHeader).contains("ADMIN");
        assertThat(rolesHeader).contains("VIEWER");
    }

    @Test
    void filter_redisReturnsEmpty_completesWithoutCallingChain() {
        // Mono.empty() from Redis causes .flatMap to be skipped — neither authenticate nor 401 is triggered.
        // This documents a subtle behavior: the filter completes silently without forwarding the request.
        when(jwtTokenProvider.validateToken("valid-token")).thenReturn(true);
        when(jwtTokenProvider.extractJti("valid-token")).thenReturn("jti-empty");
        when(redisTemplate.hasKey("token:blacklist:jti-empty")).thenReturn(Mono.empty());

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/accounts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = mock(WebFilterChain.class);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, never()).filter(any());
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }
}
