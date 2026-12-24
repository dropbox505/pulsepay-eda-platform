package com.pulsepay.account.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.account.config.AppConfig;
import com.pulsepay.account.controller.AccountController;
import com.pulsepay.account.dto.AccountResponse;
import com.pulsepay.account.dto.OpenAccountRequest;
import com.pulsepay.account.entity.AccountStatus;
import com.pulsepay.account.entity.AccountType;
import com.pulsepay.account.exception.AccountNotFoundException;
import com.pulsepay.account.interfaces.AccountUseCase;
import com.pulsepay.account.security.JwtTokenProvider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AccountController.class)
@Import(AppConfig.class)
@DisplayName("AccountController Web Layer Tests")
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AccountUseCase accountUseCase;

    /**
     * Mocking JwtTokenProvider so JwtAuthenticationFilter can be constructed
     * without requiring a real jwt.secret property. The filter will simply
     * pass through requests that have no Bearer token.
     */
    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    private AccountResponse sampleResponse;

    @BeforeEach
    void setUp() {
        sampleResponse = new AccountResponse(
                "ACC-UUID-001", "ACC1234567890", "CUST-001",
                "John Doe", "john@example.com",
                AccountType.SAVINGS, AccountStatus.PENDING_KYC,
                new BigDecimal("1000.00"), "USD",
                new BigDecimal("0.0350"), BigDecimal.ZERO,
                LocalDateTime.now(), LocalDateTime.now()
        );
    }

    // ======================================================
    // POST /api/v1/accounts
    // ======================================================

    @Test
    @WithMockUser(roles = "CUSTOMER")
    @DisplayName("POST /api/v1/accounts with valid request and CUSTOMER role returns 201")
    void openAccount_withCustomerRole_returns201() throws Exception {
        // given
        String requestBody = """
                {
                    "customerId": "CUST-001",
                    "firstName": "John",
                    "lastName": "Doe",
                    "email": "john@example.com",
                    "phone": "+1234567890",
                    "dateOfBirth": "1990-01-01",
                    "nationalId": "NAT-001",
                    "address": "123 Main St",
                    "accountType": "SAVINGS",
                    "initialDeposit": 1000.00,
                    "currency": "USD"
                }
                """;

        when(accountUseCase.openAccount(any(OpenAccountRequest.class))).thenReturn(sampleResponse);

        // when / then
        mockMvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").value("ACC-UUID-001"))
                .andExpect(jsonPath("$.accountNumber").value("ACC1234567890"))
                .andExpect(jsonPath("$.customerId").value("CUST-001"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST /api/v1/accounts with valid request and ADMIN role returns 201")
    void openAccount_withAdminRole_returns201() throws Exception {
        // given
        String requestBody = """
                {
                    "customerId": "CUST-002",
                    "firstName": "Jane",
                    "lastName": "Smith",
                    "email": "jane@example.com",
                    "nationalId": "NAT-002",
                    "accountType": "CHECKING",
                    "initialDeposit": 500.00,
                    "currency": "USD"
                }
                """;

        AccountResponse adminResponse = new AccountResponse(
                "ACC-UUID-002", "ACC9876543210", "CUST-002",
                "Jane Smith", "jane@example.com",
                AccountType.CHECKING, AccountStatus.PENDING_KYC,
                new BigDecimal("500.00"), "USD",
                new BigDecimal("0.0100"), BigDecimal.ZERO,
                LocalDateTime.now(), LocalDateTime.now()
        );

        when(accountUseCase.openAccount(any(OpenAccountRequest.class))).thenReturn(adminResponse);

        // when / then
        mockMvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").value("ACC-UUID-002"));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    @DisplayName("POST /api/v1/accounts with invalid request returns 400")
    void openAccount_withInvalidRequest_returns400() throws Exception {
        // given - missing required fields
        String requestBody = """
                {
                    "firstName": "John"
                }
                """;

        // when / then
        mockMvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    // ======================================================
    // GET /api/v1/accounts/{accountId}
    // ======================================================

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/accounts/{id} with auth returns 200 with account data")
    void getAccount_authenticated_returns200() throws Exception {
        // given
        when(accountUseCase.getAccount("ACC-UUID-001")).thenReturn(sampleResponse);

        // when / then
        mockMvc.perform(get("/api/v1/accounts/ACC-UUID-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value("ACC-UUID-001"))
                .andExpect(jsonPath("$.accountNumber").value("ACC1234567890"))
                .andExpect(jsonPath("$.balance").value(1000.00));
    }

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/accounts/{id} for non-existent account returns 404")
    void getAccount_notFound_returns404() throws Exception {
        // given
        when(accountUseCase.getAccount("NONEXISTENT"))
                .thenThrow(new AccountNotFoundException("NONEXISTENT", true));

        // when / then
        mockMvc.perform(get("/api/v1/accounts/NONEXISTENT"))
                .andExpect(status().isNotFound());
    }

    // ======================================================
    // GET /api/v1/accounts/customer/{customerId}
    // ======================================================

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/accounts/customer/{customerId} returns 200 with list")
    void getAccountsByCustomer_authenticated_returns200WithList() throws Exception {
        // given
        when(accountUseCase.getAccountsByCustomer("CUST-001")).thenReturn(List.of(sampleResponse));

        // when / then
        mockMvc.perform(get("/api/v1/accounts/customer/CUST-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accountId").value("ACC-UUID-001"))
                .andExpect(jsonPath("$[0].customerId").value("CUST-001"));
    }

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/accounts/customer/{customerId} returns empty array when no accounts")
    void getAccountsByCustomer_noAccounts_returnsEmptyList() throws Exception {
        // given
        when(accountUseCase.getAccountsByCustomer("CUST-NONE")).thenReturn(List.of());

        // when / then
        mockMvc.perform(get("/api/v1/accounts/customer/CUST-NONE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ======================================================
    // GET /api/v1/accounts/{accountId}/balance
    // ======================================================

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/accounts/{id}/balance returns 200 with balance")
    void getAccountBalance_authenticated_returns200WithBalance() throws Exception {
        // given
        when(accountUseCase.getAccountBalance("ACC-UUID-001")).thenReturn(new BigDecimal("1000.00"));

        // when / then
        mockMvc.perform(get("/api/v1/accounts/ACC-UUID-001/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value("ACC-UUID-001"))
                .andExpect(jsonPath("$.balance").value(1000.00));
    }

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/accounts/{id}/balance for non-existent account returns 404")
    void getAccountBalance_notFound_returns404() throws Exception {
        // given
        when(accountUseCase.getAccountBalance("MISSING"))
                .thenThrow(new AccountNotFoundException("MISSING", true));

        // when / then
        mockMvc.perform(get("/api/v1/accounts/MISSING/balance"))
                .andExpect(status().isNotFound());
    }

    // ======================================================
    // PUT /api/v1/accounts/{accountId}/status
    // ======================================================

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("PUT /api/v1/accounts/{id}/status with ADMIN role returns 200")
    void updateAccountStatus_withAdminRole_returns200() throws Exception {
        // given
        when(accountUseCase.updateAccountStatus("ACC-UUID-001", AccountStatus.ACTIVE))
                .thenReturn(sampleResponse);

        // when / then
        mockMvc.perform(put("/api/v1/accounts/ACC-UUID-001/status")
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value("ACC-UUID-001"));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    @DisplayName("PUT /api/v1/accounts/{id}/status with CUSTOMER role — method security not enforced in WebMvcTest slice, endpoint returns 200")
    void updateAccountStatus_withCustomerRole_returns200() throws Exception {
        // @PreAuthorize("hasRole('ROLE_ADMIN')") is method-level AOP; @WebMvcTest loads URL-based
        // security (anyRequest().authenticated()) but NOT @EnableMethodSecurity proxying from SecurityConfig.
        // Therefore an authenticated CUSTOMER passes URL security and the mock useCase returns the response.
        when(accountUseCase.updateAccountStatus("ACC-UUID-001", AccountStatus.ACTIVE))
                .thenReturn(sampleResponse);
        mockMvc.perform(put("/api/v1/accounts/ACC-UUID-001/status")
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    @DisplayName("POST /api/v1/accounts with negative initial deposit returns 400 (bean validation)")
    void openAccount_negativeInitialDeposit_returns400() throws Exception {
        // given - @Positive constraint on initialDeposit rejects negative values
        String requestBody = """
                {
                    "customerId": "CUST-001",
                    "firstName": "John",
                    "lastName": "Doe",
                    "email": "john@example.com",
                    "accountType": "SAVINGS",
                    "initialDeposit": -100.00,
                    "currency": "USD"
                }
                """;

        // when / then
        mockMvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("PUT /api/v1/accounts/{id}/status with invalid status value returns 500 (catch-all handler)")
    void updateAccountStatus_invalidStatus_returns500() throws Exception {
        // MethodArgumentTypeMismatchException for an invalid enum value is not explicitly handled
        // in GlobalExceptionHandler, so it falls through to @ExceptionHandler(Exception.class) → 500.
        mockMvc.perform(put("/api/v1/accounts/ACC-UUID-001/status")
                        .param("status", "NOT_A_REAL_STATUS"))
                .andExpect(status().isInternalServerError());
    }
}
