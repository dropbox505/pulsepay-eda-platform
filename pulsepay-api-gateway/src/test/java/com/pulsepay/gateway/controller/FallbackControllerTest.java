package com.pulsepay.gateway.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Controller-layer tests for FallbackController.
 * Uses WebTestClient.bindToController() to avoid a full Spring context and the
 * removed Spring Boot 4 @WebFluxTest / @MockBean annotations.
 */
@ExtendWith(MockitoExtension.class)
class FallbackControllerTest {

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient
                .bindToController(new FallbackController())
                .build();
    }

    // -------------------------------------------------------------------------
    // /fallback/account
    // -------------------------------------------------------------------------

    @Test
    void accountFallback_GET_returns503WithBody() {
        webTestClient.get()
                .uri("/fallback/account")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.error").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.service").isEqualTo("account-service")
                .jsonPath("$.message").isNotEmpty()
                .jsonPath("$.timestamp").isNotEmpty();
    }

    @Test
    void accountFallback_POST_returns503() {
        webTestClient.post()
                .uri("/fallback/account")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{}")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("account-service");
    }

    @Test
    void accountFallback_PUT_returns503() {
        webTestClient.put()
                .uri("/fallback/account")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{}")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("account-service");
    }

    @Test
    void accountFallback_DELETE_returns503() {
        webTestClient.delete()
                .uri("/fallback/account")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("account-service");
    }

    // -------------------------------------------------------------------------
    // /fallback/kyc
    // -------------------------------------------------------------------------

    @Test
    void kycFallback_GET_returns503WithKycService() {
        webTestClient.get()
                .uri("/fallback/kyc")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("kyc-service");
    }

    @Test
    void kycFallback_POST_returns503() {
        webTestClient.post()
                .uri("/fallback/kyc")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{}")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("kyc-service");
    }

    // -------------------------------------------------------------------------
    // /fallback/fraud
    // -------------------------------------------------------------------------

    @Test
    void fraudFallback_GET_returns503WithFraudService() {
        webTestClient.get()
                .uri("/fallback/fraud")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("fraud-service");
    }

    // -------------------------------------------------------------------------
    // /fallback/notification
    // -------------------------------------------------------------------------

    @Test
    void notificationFallback_GET_returns503() {
        webTestClient.get()
                .uri("/fallback/notification")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("notification-service");
    }

    // -------------------------------------------------------------------------
    // /fallback/audit
    // -------------------------------------------------------------------------

    @Test
    void auditFallback_GET_returns503() {
        webTestClient.get()
                .uri("/fallback/audit")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("audit-service");
    }

    // -------------------------------------------------------------------------
    // /fallback/transaction
    // -------------------------------------------------------------------------

    @Test
    void transactionFallback_GET_returns503() {
        webTestClient.get()
                .uri("/fallback/transaction")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("transaction-service");
    }

    @Test
    void transactionFallback_POST_withRequestBody_returns503() {
        webTestClient.post()
                .uri("/fallback/transaction")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"amount\":100.00,\"currency\":\"USD\"}")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("transaction-service")
                .jsonPath("$.status").isEqualTo(503);
    }

    // -------------------------------------------------------------------------
    // /fallback/user
    // -------------------------------------------------------------------------

    @Test
    void userFallback_GET_returns503() {
        webTestClient.get()
                .uri("/fallback/user")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("user-service");
    }

    @Test
    void userFallback_GET_withQueryParams_returns503IgnoringParams() {
        webTestClient.get()
                .uri("/fallback/user?accountId=acc1&page=0&size=10")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("user-service");
    }

    // -------------------------------------------------------------------------
    // CorrelationId propagation
    // -------------------------------------------------------------------------

    @Test
    void accountFallback_withCorrelationId_includesItInResponse() {
        webTestClient.get()
                .uri("/fallback/account")
                .header("X-Correlation-Id", "test-correlation-999")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.correlationId").isEqualTo("test-correlation-999");
    }

    @Test
    void accountFallback_withoutCorrelationId_correlationIdIsUnknown() {
        webTestClient.get()
                .uri("/fallback/account")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.correlationId").isEqualTo("unknown");
    }

    // -------------------------------------------------------------------------
    // Response body completeness
    // -------------------------------------------------------------------------

    @Test
    void accountFallback_responseBodyContainsAllRequiredFields() {
        webTestClient.get()
                .uri("/fallback/account")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.error").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.message").isNotEmpty()
                .jsonPath("$.service").isEqualTo("account-service")
                .jsonPath("$.timestamp").isNotEmpty()
                .jsonPath("$.correlationId").isNotEmpty();
    }

    @Test
    void unknownFallbackPath_returns404() {
        webTestClient.get()
                .uri("/fallback/unknown-service")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isNotFound();
    }
}
