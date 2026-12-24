package com.pulsepay.transaction.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.transaction.dto.TransactionRequest;
import com.pulsepay.transaction.dto.TransactionResponse;
import com.pulsepay.transaction.enums.TransactionStatus;
import com.pulsepay.transaction.enums.TransactionType;
import com.pulsepay.transaction.exception.TransactionNotFoundException;
import com.pulsepay.transaction.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TransactionController.class)
@Import(TransactionControllerTest.JacksonTestConfiguration.class)
@DisplayName("TransactionController Web Layer Tests")
class TransactionControllerTest {

    @TestConfiguration
    static class JacksonTestConfiguration {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private TransactionService transactionService;

    // @EnableJpaAuditing on the main class requires JPA metamodel even in @WebMvcTest slices
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    private UUID txId;
    private UUID sourceAccountId;
    private TransactionResponse sampleResponse;

    @BeforeEach
    void setUp() {
        txId = UUID.randomUUID();
        sourceAccountId = UUID.randomUUID();

        sampleResponse = TransactionResponse.builder()
                .id(txId)
                .idempotencyKey(UUID.randomUUID())
                .referenceNumber("TXN1234567890ABC")
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.COMPLETED)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    // ======================================================
    // POST /api/v1/transactions
    // ======================================================

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/transactions with valid body returns 201")
    void initiateTransaction_validRequest_returns201() throws Exception {
        // given
        TransactionRequest request = TransactionRequest.builder()
                .idempotencyKey(UUID.randomUUID())
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .type(TransactionType.WITHDRAWAL)
                .description("Test withdrawal")
                .build();

        when(transactionService.initiateTransaction(any(TransactionRequest.class))).thenReturn(sampleResponse);

        // when / then
        mockMvc.perform(post("/api/v1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.referenceNumber").value("TXN1234567890ABC"))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/transactions with missing required fields returns 400")
    void initiateTransaction_missingRequiredFields_returns400() throws Exception {
        // given - missing sourceAccountId and type
        String invalidRequestBody = """
                {
                    "amount": 500.00
                }
                """;

        // when / then
        mockMvc.perform(post("/api/v1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/transactions with zero amount returns 400")
    void initiateTransaction_zeroAmount_returns400() throws Exception {
        // given
        String requestBody = """
                {
                    "idempotencyKey": "%s",
                    "sourceAccountId": "%s",
                    "sourceAccountNumber": "ACC1234567890",
                    "amount": 0.00,
                    "type": "WITHDRAWAL"
                }
                """.formatted(UUID.randomUUID(), sourceAccountId);

        // when / then
        mockMvc.perform(post("/api/v1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    // ======================================================
    // GET /api/v1/transactions/{id}
    // ======================================================

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/transactions/{id} returns 200 with transaction data")
    void getTransaction_exists_returns200() throws Exception {
        // given
        when(transactionService.getTransaction(txId)).thenReturn(sampleResponse);

        // when / then
        mockMvc.perform(get("/api/v1/transactions/{id}", txId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.referenceNumber").value("TXN1234567890ABC"))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/transactions/{id} for non-existent returns 404")
    void getTransaction_notFound_returns404() throws Exception {
        // given
        when(transactionService.getTransaction(txId))
                .thenThrow(new TransactionNotFoundException("Transaction not found with id: " + txId));

        // when / then
        mockMvc.perform(get("/api/v1/transactions/{id}", txId))
                .andExpect(status().isNotFound());
    }

    // ======================================================
    // GET /api/v1/transactions/reference/{referenceNumber}
    // ======================================================

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/transactions/reference/{ref} returns 200")
    void getByReference_found_returns200() throws Exception {
        // given
        String refNumber = "TXN1234567890ABC";
        when(transactionService.getTransactionByReference(refNumber)).thenReturn(sampleResponse);

        // when / then
        mockMvc.perform(get("/api/v1/transactions/reference/{referenceNumber}", refNumber))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.referenceNumber").value(refNumber));
    }

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/transactions/reference/{ref} not found returns 404")
    void getByReference_notFound_returns404() throws Exception {
        // given
        when(transactionService.getTransactionByReference("MISSING"))
                .thenThrow(new TransactionNotFoundException("Transaction not found with reference: MISSING"));

        // when / then
        mockMvc.perform(get("/api/v1/transactions/reference/{referenceNumber}", "MISSING"))
                .andExpect(status().isNotFound());
    }

    // ======================================================
    // POST /api/v1/transactions/{id}/reverse
    // ======================================================

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/transactions/{id}/reverse with reason returns 200")
    void reverseTransaction_success_returns200() throws Exception {
        // given
        TransactionResponse reversedResponse = TransactionResponse.builder()
                .id(txId)
                .referenceNumber("TXN1234567890ABC")
                .status(TransactionStatus.REVERSED)
                .build();

        when(transactionService.reverseTransaction(eq(txId), anyString()))
                .thenReturn(reversedResponse);

        // when / then
        mockMvc.perform(post("/api/v1/transactions/{id}/reverse", txId)
                        .param("reason", "Customer requested reversal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("REVERSED"));
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/transactions/{id}/reverse without reason parameter returns 500 (catch-all handler)")
    void reverseTransaction_missingReason_returns500() throws Exception {
        // MissingServletRequestParameterException is not explicitly handled in GlobalExceptionHandler,
        // so it falls through to @ExceptionHandler(Exception.class) → 500.
        mockMvc.perform(post("/api/v1/transactions/{id}/reverse", txId))
                .andExpect(status().isInternalServerError());
    }

    // ======================================================
    // GET /api/v1/transactions/account/{accountId} (pagination)
    // ======================================================

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/transactions/account/{accountId} returns 200")
    void getAccountTransactions_returns200() throws Exception {
        // given
        org.springframework.data.domain.Page<TransactionResponse> page =
                new org.springframework.data.domain.PageImpl<>(java.util.List.of(sampleResponse));
        when(transactionService.getAccountTransactions(eq(sourceAccountId), any()))
                .thenReturn(page);

        // when / then
        mockMvc.perform(get("/api/v1/transactions/account/{accountId}", sourceAccountId)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].referenceNumber").value("TXN1234567890ABC"));
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/transactions with negative amount returns 400")
    void initiateTransaction_negativeAmount_returns400() throws Exception {
        // given - @DecimalMin(0.01) rejects negative amounts
        String requestBody = """
                {
                    "idempotencyKey": "%s",
                    "sourceAccountId": "%s",
                    "sourceAccountNumber": "ACC1234567890",
                    "amount": -100.00,
                    "type": "WITHDRAWAL"
                }
                """.formatted(UUID.randomUUID(), sourceAccountId);

        // when / then
        mockMvc.perform(post("/api/v1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/transactions with null transactionType returns 400")
    void initiateTransaction_nullType_returns400() throws Exception {
        // given - @NotNull(message = "Transaction type is required") rejects missing type
        String requestBody = """
                {
                    "idempotencyKey": "%s",
                    "sourceAccountId": "%s",
                    "sourceAccountNumber": "ACC1234567890",
                    "amount": 500.00
                }
                """.formatted(UUID.randomUUID(), sourceAccountId);

        // when / then
        mockMvc.perform(post("/api/v1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/transactions/account/{accountId} with no transactions returns 200 with empty page")
    void getAccountTransactions_empty_returns200WithEmptyPage() throws Exception {
        // given
        org.springframework.data.domain.Page<TransactionResponse> emptyPage =
                new org.springframework.data.domain.PageImpl<>(java.util.List.of());
        when(transactionService.getAccountTransactions(eq(sourceAccountId), any()))
                .thenReturn(emptyPage);

        // when / then
        mockMvc.perform(get("/api/v1/transactions/account/{accountId}", sourceAccountId)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/transactions with duplicate idempotency key returns 201 with the existing transaction")
    void initiateTransaction_duplicateIdempotencyKey_returns201WithExistingTransaction() throws Exception {
        // given - service returns the already-persisted transaction for the duplicate key
        UUID existingKey = UUID.randomUUID();
        TransactionResponse existingResponse = TransactionResponse.builder()
                .id(txId)
                .idempotencyKey(existingKey)
                .referenceNumber("TXN_EXISTING_001")
                .sourceAccountId(sourceAccountId)
                .amount(new BigDecimal("500.00"))
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.COMPLETED)
                .build();

        TransactionRequest request = TransactionRequest.builder()
                .idempotencyKey(existingKey)
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .type(TransactionType.WITHDRAWAL)
                .build();

        when(transactionService.initiateTransaction(any(TransactionRequest.class)))
                .thenReturn(existingResponse);

        // when / then - the controller always returns 201 (idempotent check is in the service)
        mockMvc.perform(post("/api/v1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.referenceNumber").value("TXN_EXISTING_001"))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }
}
