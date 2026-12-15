package com.pulsepay.transaction.client;

import com.pulsepay.transaction.exception.ServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccountServiceClientFallback Unit Tests")
class AccountServiceClientFallbackTest {

    private AccountServiceClientFallback fallbackFactory;
    private RuntimeException cause;
    private AccountServiceClient fallback;

    @BeforeEach
    void setUp() {
        fallbackFactory = new AccountServiceClientFallback();
        cause = new RuntimeException("Connection refused: account-service is down");
        fallback = fallbackFactory.create(cause);
    }

    // ======================================================
    // getAccount fallback
    // ======================================================

    @Test
    @DisplayName("getAccount fallback throws ServiceUnavailableException with cause message")
    void getAccount_fallback_throwsServiceUnavailableException() {
        // given
        UUID accountId = UUID.randomUUID();

        // when / then
        assertThatThrownBy(() -> fallback.getAccount(accountId))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Account service unavailable");
    }

    @Test
    @DisplayName("getAccount fallback exception message includes the original cause")
    void getAccount_fallback_includesCauseMessage() {
        // given
        UUID accountId = UUID.randomUUID();

        // when / then
        assertThatThrownBy(() -> fallback.getAccount(accountId))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Connection refused");
    }

    // ======================================================
    // getAccountDetail fallback
    // ======================================================

    @Test
    @DisplayName("getAccountDetail fallback returns a minimal AccountDetailResponse without throwing")
    void getAccountDetail_fallback_returnsMinimalResponse() {
        // given
        UUID accountId = UUID.randomUUID();

        // when
        AccountDetailResponse result = fallback.getAccountDetail(accountId);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(accountId);
        assertThat(result.getAccountNumber()).isEqualTo("UNAVAILABLE");
        assertThat(result.getAccountType()).isEqualTo("SAVINGS");
    }

    @Test
    @DisplayName("getAccountDetail fallback returns customer detail with placeholder values")
    void getAccountDetail_fallback_returnsCustomerPlaceholders() {
        // given
        UUID accountId = UUID.randomUUID();

        // when
        AccountDetailResponse result = fallback.getAccountDetail(accountId);

        // then
        assertThat(result.getCustomer()).isNotNull();
        assertThat(result.getCustomer().getCustomerId()).isEqualTo("N/A");
        assertThat(result.getCustomer().getFirstName()).isEqualTo("Account");
        assertThat(result.getCustomer().getLastName()).isEqualTo("Holder");
        assertThat(result.getCustomer().getEmail()).isEqualTo("N/A");
    }

    // ======================================================
    // debitAccount fallback
    // ======================================================

    @Test
    @DisplayName("debitAccount fallback throws ServiceUnavailableException")
    void debitAccount_fallback_throwsServiceUnavailableException() {
        // given
        UUID accountId = UUID.randomUUID();
        BalanceUpdateRequest request = BalanceUpdateRequest.builder()
                .amount(new BigDecimal("100.00"))
                .currency("INR")
                .transactionReference("TXN001")
                .description("Test debit")
                .build();

        // when / then
        assertThatThrownBy(() -> fallback.debitAccount(accountId, request))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Account service unavailable for debit");
    }

    @Test
    @DisplayName("debitAccount fallback exception includes cause message")
    void debitAccount_fallback_includesCauseInMessage() {
        // given
        UUID accountId = UUID.randomUUID();
        BalanceUpdateRequest request = BalanceUpdateRequest.builder()
                .amount(new BigDecimal("200.00"))
                .currency("INR")
                .transactionReference("TXN002")
                .build();

        // when / then
        assertThatThrownBy(() -> fallback.debitAccount(accountId, request))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Connection refused");
    }

    // ======================================================
    // creditAccount fallback
    // ======================================================

    @Test
    @DisplayName("creditAccount fallback throws ServiceUnavailableException")
    void creditAccount_fallback_throwsServiceUnavailableException() {
        // given
        UUID accountId = UUID.randomUUID();
        BalanceUpdateRequest request = BalanceUpdateRequest.builder()
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .transactionReference("TXN003")
                .description("Test credit")
                .build();

        // when / then
        assertThatThrownBy(() -> fallback.creditAccount(accountId, request))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Account service unavailable for credit");
    }

    @Test
    @DisplayName("creditAccount fallback exception includes cause message")
    void creditAccount_fallback_includesCauseInMessage() {
        // given
        UUID accountId = UUID.randomUUID();
        BalanceUpdateRequest request = BalanceUpdateRequest.builder()
                .amount(new BigDecimal("750.00"))
                .currency("INR")
                .transactionReference("TXN004")
                .build();

        // when / then
        assertThatThrownBy(() -> fallback.creditAccount(accountId, request))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Connection refused");
    }

    // ======================================================
    // FallbackFactory create method
    // ======================================================

    @Test
    @DisplayName("create: returns a non-null AccountServiceClient fallback instance")
    void create_returnsNonNullFallbackInstance() {
        // when
        AccountServiceClient result = fallbackFactory.create(new RuntimeException("some error"));

        // then
        assertThat(result).isNotNull();
    }

    @Test
    @DisplayName("create: different causes produce different error messages")
    void create_differentCauses_produceDifferentMessages() {
        // given
        RuntimeException cause1 = new RuntimeException("Timeout");
        RuntimeException cause2 = new RuntimeException("Connection refused");
        UUID accountId = UUID.randomUUID();
        BalanceUpdateRequest req = BalanceUpdateRequest.builder()
                .amount(BigDecimal.TEN).currency("INR").transactionReference("TXN").build();

        AccountServiceClient fallback1 = fallbackFactory.create(cause1);
        AccountServiceClient fallback2 = fallbackFactory.create(cause2);

        // when / then
        assertThatThrownBy(() -> fallback1.debitAccount(accountId, req))
                .hasMessageContaining("Timeout");
        assertThatThrownBy(() -> fallback2.debitAccount(accountId, req))
                .hasMessageContaining("Connection refused");
    }

    // ======================================================
    // Null cause message tests
    // ======================================================

    @Test
    @DisplayName("getAccount fallback with null cause message still throws ServiceUnavailableException")
    void getAccount_nullCauseMessage_throwsServiceUnavailableException() {
        // given - cause with null message (e.g. new RuntimeException() with no message)
        RuntimeException nullMessageCause = new RuntimeException((String) null);
        AccountServiceClient nullMsgFallback = fallbackFactory.create(nullMessageCause);
        UUID accountId = UUID.randomUUID();

        // when / then - still throws ServiceUnavailableException, message contains "null" (toString of null)
        assertThatThrownBy(() -> nullMsgFallback.getAccount(accountId))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Account service unavailable");
    }

    @Test
    @DisplayName("getAccountDetail with a cause that has a non-standard message still returns minimal response")
    void getAccountDetail_causeWithCustomMessage_returnsMinimalResponse() {
        // given - simulate a feign-like 503 exception as the cause
        RuntimeException feign503 = new RuntimeException("503 Service Unavailable - account-service");
        AccountServiceClient feignFallback = fallbackFactory.create(feign503);
        UUID accountId = UUID.randomUUID();

        // when
        AccountDetailResponse result = feignFallback.getAccountDetail(accountId);

        // then - returns minimal placeholder response regardless of cause
        assertThat(result).isNotNull();
        assertThat(result.getAccountNumber()).isEqualTo("UNAVAILABLE");
        assertThat(result.getId()).isEqualTo(accountId);
    }

    @Test
    @DisplayName("debitAccount fallback with null cause message still throws ServiceUnavailableException")
    void debitAccount_nullCauseMessage_throwsServiceUnavailableException() {
        // given
        RuntimeException nullMessageCause = new RuntimeException((String) null);
        AccountServiceClient nullMsgFallback = fallbackFactory.create(nullMessageCause);
        UUID accountId = UUID.randomUUID();
        BalanceUpdateRequest request = BalanceUpdateRequest.builder()
                .amount(new BigDecimal("100.00"))
                .currency("INR")
                .transactionReference("TXN_NULL_MSG")
                .build();

        // when / then
        assertThatThrownBy(() -> nullMsgFallback.debitAccount(accountId, request))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Account service unavailable for debit");
    }

    @Test
    @DisplayName("creditAccount fallback with null cause message still throws ServiceUnavailableException")
    void creditAccount_nullCauseMessage_throwsServiceUnavailableException() {
        // given
        RuntimeException nullMessageCause = new RuntimeException((String) null);
        AccountServiceClient nullMsgFallback = fallbackFactory.create(nullMessageCause);
        UUID accountId = UUID.randomUUID();
        BalanceUpdateRequest request = BalanceUpdateRequest.builder()
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .transactionReference("TXN_NULL_CREDIT")
                .build();

        // when / then
        assertThatThrownBy(() -> nullMsgFallback.creditAccount(accountId, request))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Account service unavailable for credit");
    }
}
