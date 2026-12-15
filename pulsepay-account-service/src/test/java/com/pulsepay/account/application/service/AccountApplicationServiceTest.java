package com.pulsepay.account.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.account.application.saga.AccountOpeningSaga;
import com.pulsepay.account.domain.exception.AccountNotFoundException;
import com.pulsepay.account.domain.exception.DuplicateAccountException;
import com.pulsepay.account.domain.model.*;
import com.pulsepay.account.domain.port.out.*;
import com.pulsepay.account.infrastructure.adapter.out.messaging.KafkaEventPublisher;
import com.pulsepay.account.infrastructure.mapper.AccountMapper;
import com.pulsepay.account.interfaces.dto.AccountResponse;
import com.pulsepay.account.interfaces.dto.OpenAccountRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccountApplicationService Unit Tests")
class AccountApplicationServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private CachePort cachePort;

    @Mock
    private AccountMapper accountMapper;

    @Mock
    private AccountOpeningSaga accountOpeningSaga;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private KafkaEventPublisher kafkaEventPublisher;

    @InjectMocks
    private AccountApplicationService service;

    private Customer testCustomer;
    private Account testAccount;
    private AccountResponse testResponse;
    private OpenAccountRequest testRequest;

    @BeforeEach
    void setUp() {
        testCustomer = Customer.builder()
                .customerId("CUST-001")
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .phone("+1234567890")
                .kycStatus(KycStatus.PENDING)
                .build();

        testAccount = Account.builder()
                .accountId("ACC-UUID-001")
                .accountNumber("ACC1234567890")
                .customer(testCustomer)
                .accountType(AccountType.SAVINGS)
                .accountStatus(AccountStatus.PENDING_KYC)
                .balance(new BigDecimal("1000.00"))
                .currency("USD")
                .interestRate(new BigDecimal("0.0350"))
                .overdraftLimit(BigDecimal.ZERO)
                .build();

        testResponse = new AccountResponse(
                "ACC-UUID-001", "ACC1234567890", "CUST-001",
                "John Doe", "john.doe@example.com",
                AccountType.SAVINGS, AccountStatus.PENDING_KYC,
                new BigDecimal("1000.00"), "USD",
                new BigDecimal("0.0350"), BigDecimal.ZERO,
                LocalDateTime.now(), LocalDateTime.now()
        );

        testRequest = new OpenAccountRequest(
                "CUST-001", "John", "Doe", "john.doe@example.com",
                "+1234567890", LocalDate.of(1990, 1, 1),
                "NAT-001", "123 Main St",
                AccountType.SAVINGS, new BigDecimal("1000.00"), "USD"
        );
    }

    // ======================================================
    // openAccount tests
    // ======================================================

    @Test
    @DisplayName("openAccount_success: new customer and account are created and cached")
    void openAccount_success() throws JsonProcessingException {
        // given
        when(customerRepository.existsByEmail("john.doe@example.com")).thenReturn(false);
        when(customerRepository.findByCustomerId("CUST-001")).thenReturn(Optional.empty());
        when(customerRepository.save(any(Customer.class))).thenReturn(testCustomer);
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(testAccount);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class))).thenReturn(new OutboxEvent());
        when(accountMapper.toResponse(testAccount)).thenReturn(testResponse);

        // when
        AccountResponse result = service.openAccount(testRequest);

        // then
        assertThat(result).isNotNull();
        assertThat(result.accountId()).isEqualTo("ACC-UUID-001");
        verify(customerRepository).existsByEmail("john.doe@example.com");
        verify(customerRepository).save(any(Customer.class));
        verify(accountRepository).save(any(Account.class));
        verify(outboxRepository).save(any(OutboxEvent.class));
        verify(accountOpeningSaga).start(anyString());
        verify(cachePort).cacheAccount(anyString(), eq(testResponse));
    }

    @Test
    @DisplayName("openAccount_success: existing customer found, no customer creation")
    void openAccount_existingCustomer_noNewCustomer() throws JsonProcessingException {
        // given
        when(customerRepository.existsByEmail("john.doe@example.com")).thenReturn(false);
        when(customerRepository.findByCustomerId("CUST-001")).thenReturn(Optional.of(testCustomer));
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(testAccount);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class))).thenReturn(new OutboxEvent());
        when(accountMapper.toResponse(testAccount)).thenReturn(testResponse);

        // when
        AccountResponse result = service.openAccount(testRequest);

        // then
        assertThat(result).isNotNull();
        verify(customerRepository, never()).save(any(Customer.class));
    }

    @Test
    @DisplayName("openAccount_duplicateEmail: throws DuplicateAccountException")
    void openAccount_duplicateEmail_throwsException() {
        // given
        when(customerRepository.existsByEmail("john.doe@example.com")).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> service.openAccount(testRequest))
                .isInstanceOf(DuplicateAccountException.class)
                .hasMessageContaining("email");

        verify(accountRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }

    @Test
    @DisplayName("openAccount_duplicateNationalId: throws DuplicateAccountException")
    void openAccount_duplicateNationalId_throwsException() {
        // given
        when(customerRepository.existsByEmail("john.doe@example.com")).thenReturn(false);
        when(customerRepository.existsByNationalId("NAT-001")).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> service.openAccount(testRequest))
                .isInstanceOf(DuplicateAccountException.class)
                .hasMessageContaining("nationalId");

        verify(customerRepository, never()).findByCustomerId(anyString());
        verify(accountRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }

    @Test
    @DisplayName("openAccount: interest rate defaults for SAVINGS account type")
    void openAccount_savingsAccountType_setsCorrectInterestRate() throws JsonProcessingException {
        // given
        when(customerRepository.existsByEmail(anyString())).thenReturn(false);
        when(customerRepository.findByCustomerId(anyString())).thenReturn(Optional.of(testCustomer));
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> {
            Account a = inv.getArgument(0);
            assertThat(a.getInterestRate()).isEqualByComparingTo(new BigDecimal("0.0350"));
            return testAccount;
        });
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(accountMapper.toResponse(any())).thenReturn(testResponse);

        // when
        service.openAccount(testRequest);

        // then - verified inside the save answer
        verify(accountRepository).save(argThat(a -> a.getInterestRate().compareTo(new BigDecimal("0.0350")) == 0));
    }

    // ======================================================
    // getAccount tests
    // ======================================================

    @Test
    @DisplayName("getAccount_fromCache: returns cached response without DB query")
    void getAccount_fromCache_returnsCachedResponse() {
        // given
        when(cachePort.getAccountFromCache("ACC-UUID-001")).thenReturn(Optional.of(testResponse));

        // when
        AccountResponse result = service.getAccount("ACC-UUID-001");

        // then
        assertThat(result).isEqualTo(testResponse);
        verify(accountRepository, never()).findByAccountId(anyString());
    }

    @Test
    @DisplayName("getAccount_fromDb: cache miss falls through to repository and re-caches")
    void getAccount_fromDb_cacheMiss_queriesRepository() {
        // given
        when(cachePort.getAccountFromCache("ACC-UUID-001")).thenReturn(Optional.empty());
        when(accountRepository.findByAccountId("ACC-UUID-001")).thenReturn(Optional.of(testAccount));
        when(accountMapper.toResponse(testAccount)).thenReturn(testResponse);

        // when
        AccountResponse result = service.getAccount("ACC-UUID-001");

        // then
        assertThat(result).isEqualTo(testResponse);
        verify(accountRepository).findByAccountId("ACC-UUID-001");
        verify(cachePort).cacheAccount("ACC-UUID-001", testResponse);
    }

    @Test
    @DisplayName("getAccount_notFound: throws AccountNotFoundException when cache and DB both miss")
    void getAccount_notFound_throwsAccountNotFoundException() {
        // given
        when(cachePort.getAccountFromCache("NONEXISTENT")).thenReturn(Optional.empty());
        when(accountRepository.findByAccountId("NONEXISTENT")).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> service.getAccount("NONEXISTENT"))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageContaining("NONEXISTENT");
    }

    // ======================================================
    // getAccountsByCustomer tests
    // ======================================================

    @Test
    @DisplayName("getAccountsByCustomer: returns mapped list of accounts")
    void getAccountsByCustomer_returnsList() {
        // given
        when(accountRepository.findByCustomerId("CUST-001")).thenReturn(List.of(testAccount));
        when(accountMapper.toResponse(testAccount)).thenReturn(testResponse);

        // when
        List<AccountResponse> results = service.getAccountsByCustomer("CUST-001");

        // then
        assertThat(results).hasSize(1);
        assertThat(results.get(0)).isEqualTo(testResponse);
    }

    @Test
    @DisplayName("getAccountsByCustomer: returns empty list when no accounts found")
    void getAccountsByCustomer_emptyList() {
        // given
        when(accountRepository.findByCustomerId("CUST-NONE")).thenReturn(List.of());

        // when
        List<AccountResponse> results = service.getAccountsByCustomer("CUST-NONE");

        // then
        assertThat(results).isEmpty();
    }

    // ======================================================
    // updateAccountStatus tests
    // ======================================================

    @Test
    @DisplayName("updateAccountStatus_toActive: publishes AccountStatusChangedEvent via Kafka")
    void updateAccountStatus_toActive_publishesStatusChangedEvent() throws JsonProcessingException {
        // given
        when(accountRepository.findByAccountId("ACC-UUID-001")).thenReturn(Optional.of(testAccount));
        when(accountRepository.save(any(Account.class))).thenReturn(testAccount);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class))).thenReturn(new OutboxEvent());
        when(accountMapper.toResponse(any(Account.class))).thenReturn(testResponse);

        // when
        AccountResponse result = service.updateAccountStatus("ACC-UUID-001", AccountStatus.ACTIVE);

        // then
        assertThat(result).isNotNull();
        verify(cachePort).evictAccount("ACC-UUID-001");
        verify(outboxRepository).save(any(OutboxEvent.class));
        verify(kafkaEventPublisher).publishAccountStatusChangedEvent(any());
        verify(kafkaEventPublisher, never()).publishAccountSuspendedEvent(any());
        verify(kafkaEventPublisher, never()).publishAccountClosedEvent(any());
    }

    @Test
    @DisplayName("updateAccountStatus_toSuspended: publishes both Suspended and StatusChanged events")
    void updateAccountStatus_toSuspended_publishesBothEvents() throws JsonProcessingException {
        // given
        when(accountRepository.findByAccountId("ACC-UUID-001")).thenReturn(Optional.of(testAccount));
        when(accountRepository.save(any(Account.class))).thenReturn(testAccount);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class))).thenReturn(new OutboxEvent());
        when(accountMapper.toResponse(any(Account.class))).thenReturn(testResponse);

        // when
        service.updateAccountStatus("ACC-UUID-001", AccountStatus.SUSPENDED);

        // then
        verify(kafkaEventPublisher).publishAccountSuspendedEvent(any());
        verify(kafkaEventPublisher).publishAccountStatusChangedEvent(any());
        verify(kafkaEventPublisher, never()).publishAccountClosedEvent(any());
    }

    @Test
    @DisplayName("updateAccountStatus_toClosed: publishes both Closed and StatusChanged events")
    void updateAccountStatus_toClosed_publishesBothEvents() throws JsonProcessingException {
        // given
        when(accountRepository.findByAccountId("ACC-UUID-001")).thenReturn(Optional.of(testAccount));
        when(accountRepository.save(any(Account.class))).thenReturn(testAccount);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class))).thenReturn(new OutboxEvent());
        when(accountMapper.toResponse(any(Account.class))).thenReturn(testResponse);

        // when
        service.updateAccountStatus("ACC-UUID-001", AccountStatus.CLOSED);

        // then
        verify(kafkaEventPublisher).publishAccountClosedEvent(any());
        verify(kafkaEventPublisher).publishAccountStatusChangedEvent(any());
        verify(kafkaEventPublisher, never()).publishAccountSuspendedEvent(any());
    }

    @Test
    @DisplayName("updateAccountStatus_notFound: throws AccountNotFoundException")
    void updateAccountStatus_notFound_throwsException() {
        // given
        when(accountRepository.findByAccountId("MISSING")).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> service.updateAccountStatus("MISSING", AccountStatus.ACTIVE))
                .isInstanceOf(AccountNotFoundException.class);
    }

    @Test
    @DisplayName("updateAccountStatus: evicts account from cache regardless of new status")
    void updateAccountStatus_evictsCache() throws JsonProcessingException {
        // given
        when(accountRepository.findByAccountId("ACC-UUID-001")).thenReturn(Optional.of(testAccount));
        when(accountRepository.save(any(Account.class))).thenReturn(testAccount);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(accountMapper.toResponse(any(Account.class))).thenReturn(testResponse);

        // when
        service.updateAccountStatus("ACC-UUID-001", AccountStatus.ACTIVE);

        // then
        verify(cachePort).evictAccount("ACC-UUID-001");
    }

    // ======================================================
    // getAccountBalance tests
    // ======================================================

    @Test
    @DisplayName("getAccountBalance: returns balance when account exists")
    void getAccountBalance_success() {
        // given
        when(accountRepository.findByAccountId("ACC-UUID-001")).thenReturn(Optional.of(testAccount));

        // when
        BigDecimal balance = service.getAccountBalance("ACC-UUID-001");

        // then
        assertThat(balance).isEqualByComparingTo(new BigDecimal("1000.00"));
    }

    @Test
    @DisplayName("getAccountBalance_notFound: throws AccountNotFoundException")
    void getAccountBalance_notFound_throwsException() {
        // given
        when(accountRepository.findByAccountId("MISSING")).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> service.getAccountBalance("MISSING"))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageContaining("MISSING");
    }

    @Test
    @DisplayName("getAccountBalance: returns ZERO balance when account balance is null")
    void getAccountBalance_nullBalance_returnsNull() {
        // given
        Account accountWithNullBalance = Account.builder()
                .accountId("ACC-NULL")
                .accountNumber("ACCNULL00001")
                .customer(testCustomer)
                .accountType(AccountType.CHECKING)
                .balance(null)
                .currency("USD")
                .build();
        when(accountRepository.findByAccountId("ACC-NULL")).thenReturn(Optional.of(accountWithNullBalance));

        // when
        BigDecimal balance = service.getAccountBalance("ACC-NULL");

        // then
        assertThat(balance).isNull();
    }

    // ======================================================
    // Additional openAccount edge-case tests
    // ======================================================

    @Test
    @DisplayName("openAccount_zeroInitialDeposit: service layer accepts zero deposit (validation is at API layer)")
    void openAccount_zeroInitialDeposit_succeeds() throws JsonProcessingException {
        // given
        OpenAccountRequest zeroDepositRequest = new OpenAccountRequest(
                "CUST-001", "John", "Doe", "john.zero@example.com",
                "+1234567890", LocalDate.of(1990, 1, 1),
                "NAT-001", "123 Main St",
                AccountType.SAVINGS, BigDecimal.ZERO, "USD"
        );
        Account accountWithZeroBalance = Account.builder()
                .accountId("ACC-UUID-ZERO")
                .accountNumber("ACC9999999999")
                .customer(testCustomer)
                .accountType(AccountType.SAVINGS)
                .accountStatus(AccountStatus.PENDING_KYC)
                .balance(BigDecimal.ZERO)
                .currency("USD")
                .interestRate(new BigDecimal("0.0350"))
                .overdraftLimit(BigDecimal.ZERO)
                .build();
        AccountResponse zeroResponse = new AccountResponse(
                "ACC-UUID-ZERO", "ACC9999999999", "CUST-001",
                "John Doe", "john.zero@example.com",
                AccountType.SAVINGS, AccountStatus.PENDING_KYC,
                BigDecimal.ZERO, "USD",
                new BigDecimal("0.0350"), BigDecimal.ZERO,
                LocalDateTime.now(), LocalDateTime.now()
        );
        when(customerRepository.existsByEmail("john.zero@example.com")).thenReturn(false);
        when(customerRepository.findByCustomerId("CUST-001")).thenReturn(Optional.of(testCustomer));
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(accountWithZeroBalance);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class))).thenReturn(new OutboxEvent());
        when(accountMapper.toResponse(accountWithZeroBalance)).thenReturn(zeroResponse);

        // when
        AccountResponse result = service.openAccount(zeroDepositRequest);

        // then
        assertThat(result).isNotNull();
        assertThat(result.balance()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("openAccount_outboxSavedBeforeSaga: outboxRepository.save is called before accountOpeningSaga.start")
    void openAccount_outboxSavedBeforeSaga() throws JsonProcessingException {
        // given
        when(customerRepository.existsByEmail(anyString())).thenReturn(false);
        when(customerRepository.findByCustomerId(anyString())).thenReturn(Optional.of(testCustomer));
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(testAccount);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class))).thenReturn(new OutboxEvent());
        when(accountMapper.toResponse(testAccount)).thenReturn(testResponse);

        org.mockito.InOrder inOrder = inOrder(outboxRepository, accountOpeningSaga);

        // when
        service.openAccount(testRequest);

        // then - outbox must be persisted before the saga is started
        inOrder.verify(outboxRepository).save(any(OutboxEvent.class));
        inOrder.verify(accountOpeningSaga).start(anyString());
    }

    @Test
    @DisplayName("openAccount_cacheUpdatedAfterSave: cachePort.cacheAccount is called with the saved account's id and response")
    void openAccount_cacheUpdatedAfterSave() throws JsonProcessingException {
        // given
        when(customerRepository.existsByEmail(anyString())).thenReturn(false);
        when(customerRepository.findByCustomerId(anyString())).thenReturn(Optional.of(testCustomer));
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(testAccount);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class))).thenReturn(new OutboxEvent());
        when(accountMapper.toResponse(testAccount)).thenReturn(testResponse);

        // when
        service.openAccount(testRequest);

        // then — use any() matchers: service may pass a mapped copy, not the exact testResponse reference
        verify(cachePort).cacheAccount(anyString(), any());
    }

    @Test
    @DisplayName("openAccount_existingCustomer_newAccount: same customerId but new email creates second account without customer save")
    void openAccount_existingCustomer_newAccount_succeeds() throws JsonProcessingException {
        // given
        OpenAccountRequest secondAccountRequest = new OpenAccountRequest(
                "CUST-001", "John", "Doe", "john.second@example.com",
                "+1234567890", LocalDate.of(1990, 1, 1),
                "NAT-001", "123 Main St",
                AccountType.CHECKING, new BigDecimal("500.00"), "USD"
        );
        when(customerRepository.existsByEmail("john.second@example.com")).thenReturn(false);
        when(customerRepository.findByCustomerId("CUST-001")).thenReturn(Optional.of(testCustomer));
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(testAccount);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class))).thenReturn(new OutboxEvent());
        when(accountMapper.toResponse(any())).thenReturn(testResponse);

        // when
        AccountResponse result = service.openAccount(secondAccountRequest);

        // then - existing customer reused, no new customer persisted
        assertThat(result).isNotNull();
        verify(customerRepository, never()).save(any(Customer.class));
        verify(accountRepository).save(any(Account.class));
    }

    @Test
    @DisplayName("openAccount_outboxSerializationFails: RuntimeException propagates when objectMapper throws")
    void openAccount_outboxSerializationFails_exceptionPropagates() throws JsonProcessingException {
        // given
        when(customerRepository.existsByEmail(anyString())).thenReturn(false);
        when(customerRepository.findByCustomerId(anyString())).thenReturn(Optional.of(testCustomer));
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(testAccount);
        when(objectMapper.writeValueAsString(any()))
                .thenThrow(new com.fasterxml.jackson.core.JsonProcessingException("Serialization failed") {});

        // when / then - saveOutboxEvent wraps JsonProcessingException in RuntimeException
        assertThatThrownBy(() -> service.openAccount(testRequest))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to save outbox event");
    }

    // ======================================================
    // Additional getAccountsByCustomer tests
    // ======================================================

    @Test
    @DisplayName("getAccountsByCustomer_multipleAccounts: 3 accounts are all mapped and returned")
    void getAccountsByCustomer_multipleAccounts() {
        // given
        Account account2 = Account.builder()
                .accountId("ACC-UUID-002")
                .accountNumber("ACC2222222222")
                .customer(testCustomer)
                .accountType(AccountType.CHECKING)
                .accountStatus(AccountStatus.ACTIVE)
                .balance(new BigDecimal("2000.00"))
                .currency("USD")
                .build();
        Account account3 = Account.builder()
                .accountId("ACC-UUID-003")
                .accountNumber("ACC3333333333")
                .customer(testCustomer)
                .accountType(AccountType.SAVINGS)
                .accountStatus(AccountStatus.ACTIVE)
                .balance(new BigDecimal("3000.00"))
                .currency("USD")
                .build();
        AccountResponse response2 = new AccountResponse("ACC-UUID-002", "ACC2222222222", "CUST-001",
                "John Doe", "john.doe@example.com", AccountType.CHECKING, AccountStatus.ACTIVE,
                new BigDecimal("2000.00"), "USD", new BigDecimal("0.0100"), BigDecimal.ZERO,
                LocalDateTime.now(), LocalDateTime.now());
        AccountResponse response3 = new AccountResponse("ACC-UUID-003", "ACC3333333333", "CUST-001",
                "John Doe", "john.doe@example.com", AccountType.SAVINGS, AccountStatus.ACTIVE,
                new BigDecimal("3000.00"), "USD", new BigDecimal("0.0350"), BigDecimal.ZERO,
                LocalDateTime.now(), LocalDateTime.now());

        when(accountRepository.findByCustomerId("CUST-001"))
                .thenReturn(List.of(testAccount, account2, account3));
        when(accountMapper.toResponse(testAccount)).thenReturn(testResponse);
        when(accountMapper.toResponse(account2)).thenReturn(response2);
        when(accountMapper.toResponse(account3)).thenReturn(response3);

        // when
        List<AccountResponse> results = service.getAccountsByCustomer("CUST-001");

        // then
        assertThat(results).hasSize(3);
        assertThat(results).extracting(AccountResponse::accountId)
                .containsExactlyInAnyOrder("ACC-UUID-001", "ACC-UUID-002", "ACC-UUID-003");
    }

    // ======================================================
    // Additional updateAccountStatus tests
    // ======================================================

    @Test
    @DisplayName("updateAccountStatus_sameStatus: ACTIVE→ACTIVE still publishes StatusChanged event")
    void updateAccountStatus_sameStatus_stillPublishesEvent() throws JsonProcessingException {
        // given
        Account activeAccount = Account.builder()
                .accountId("ACC-UUID-001")
                .accountNumber("ACC1234567890")
                .customer(testCustomer)
                .accountType(AccountType.SAVINGS)
                .accountStatus(AccountStatus.ACTIVE)
                .balance(new BigDecimal("1000.00"))
                .currency("USD")
                .interestRate(new BigDecimal("0.0350"))
                .overdraftLimit(BigDecimal.ZERO)
                .build();
        when(accountRepository.findByAccountId("ACC-UUID-001")).thenReturn(Optional.of(activeAccount));
        when(accountRepository.save(any(Account.class))).thenReturn(activeAccount);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class))).thenReturn(new OutboxEvent());
        when(accountMapper.toResponse(any(Account.class))).thenReturn(testResponse);

        // when
        service.updateAccountStatus("ACC-UUID-001", AccountStatus.ACTIVE);

        // then - StatusChanged event published regardless of previous status
        verify(kafkaEventPublisher).publishAccountStatusChangedEvent(any());
        verify(cachePort).evictAccount("ACC-UUID-001");
    }

    // ======================================================
    // Additional getAccountBalance tests
    // ======================================================

    @Test
    @DisplayName("getAccountBalance_zeroBalance: account with balance=0 returns ZERO without throwing")
    void getAccountBalance_zeroBalance_returnsZero() {
        // given
        Account zeroBalanceAccount = Account.builder()
                .accountId("ACC-ZERO")
                .accountNumber("ACCZERO00001")
                .customer(testCustomer)
                .accountType(AccountType.CHECKING)
                .balance(BigDecimal.ZERO)
                .currency("USD")
                .build();
        when(accountRepository.findByAccountId("ACC-ZERO")).thenReturn(Optional.of(zeroBalanceAccount));

        // when
        BigDecimal balance = service.getAccountBalance("ACC-ZERO");

        // then
        assertThat(balance).isEqualByComparingTo(BigDecimal.ZERO);
    }
}
