package com.pulsepay.account.service;

import com.pulsepay.account.dto.AccountResponse;
import com.pulsepay.account.dto.OpenAccountRequest;
import com.pulsepay.account.dto.BalanceUpdateRequest;
import com.pulsepay.account.entity.*;
import com.pulsepay.account.events.AccountClosedEvent;
import com.pulsepay.account.events.AccountOpenedEvent;
import com.pulsepay.account.events.AccountStatusChangedEvent;
import com.pulsepay.account.events.AccountSuspendedEvent;
import com.pulsepay.account.exception.AccountNotFoundException;
import com.pulsepay.account.exception.DuplicateAccountException;
import com.pulsepay.account.interfaces.*;
import com.pulsepay.account.repository.BalanceOperationRepository;
import com.pulsepay.account.kafka.producer.KafkaEventPublisher;
import com.pulsepay.account.mapper.AccountMapper;
import com.pulsepay.account.saga.AccountOpeningSaga;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Application service orchestrating account lifecycle operations including opening, retrieval, status updates, and balance queries.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AccountApplicationService implements AccountUseCase {

    private static final String ACCOUNT_NUMBER_PREFIX = "ACC";
    private static final int ACCOUNT_NUMBER_DIGITS = 10;
    private static final int MAX_RETRY_ATTEMPTS = 3;

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final OutboxRepository outboxRepository;
    private final EventPublisher eventPublisher;
    private final CachePort cachePort;
    private final AccountMapper accountMapper;
    private final AccountOpeningSaga accountOpeningSaga;
    private final ObjectMapper objectMapper;
    private final KafkaEventPublisher kafkaEventPublisher;
    private final BalanceOperationRepository balanceOperationRepository;

    /** Opens a new bank account for the given customer, persists it, and initiates the account-opening saga. */
    @Override
    @Transactional
    public AccountResponse openAccount(OpenAccountRequest request) {
        log.info("Opening account for customer: {}", request.customerId());

        // Check for duplicate email
        if (customerRepository.existsByEmail(request.email())) {
            throw new DuplicateAccountException("email", request.email());
        }
        if (request.nationalId() != null && !request.nationalId().isBlank()
                && customerRepository.existsByNationalId(request.nationalId())) {
            throw new DuplicateAccountException("nationalId", request.nationalId());
        }

        // Find or create customer
        Customer customer = customerRepository.findByCustomerId(request.customerId())
            .orElseGet(() -> createCustomer(request));

        // Generate unique account number
        String accountNumber = generateUniqueAccountNumber();
        String accountId = UUID.randomUUID().toString();

        // Set interest rate based on account type
        BigDecimal interestRate = getDefaultInterestRate(request.accountType());

        // Create account entity
        Account account = Account.builder()
            .accountId(accountId)
            .accountNumber(accountNumber)
            .customer(customer)
            .accountType(request.accountType())
            .accountStatus(AccountStatus.PENDING_KYC)
            .balance(request.initialDeposit())
            .currency(request.currency() != null ? request.currency() : "USD")
            .interestRate(interestRate)
            .overdraftLimit(BigDecimal.ZERO)
            .build();

        Account savedAccount = accountRepository.save(account);
        log.info("Account created with ID: {} and number: {}", accountId, accountNumber);

        // Create and save outbox event (Outbox Pattern)
        AccountOpenedEvent event = buildAccountOpenedEvent(savedAccount);
        saveOutboxEvent(savedAccount, event);

        // Start the account opening saga
        accountOpeningSaga.start(accountId);

        AccountResponse response = accountMapper.toResponse(savedAccount);

        // Cache the account
        cachePort.cacheAccount(accountId, response);

        log.info("Account opening process initiated successfully for accountId: {}", accountId);
        return response;
    }

    /** Retrieves account details by ID, checking the cache before querying the database. */
    @Override
    public AccountResponse getAccount(String accountId) {
        log.debug("Retrieving account: {}", accountId);

        // Try cache first
        Optional<AccountResponse> cached = cachePort.getAccountFromCache(accountId);
        if (cached.isPresent()) {
            log.debug("Account found in cache: {}", accountId);
            return cached.get();
        }

        Account account = accountRepository.findByAccountId(accountId)
            .orElseThrow(() -> new AccountNotFoundException(accountId, true));

        AccountResponse response = accountMapper.toResponse(account);
        cachePort.cacheAccount(accountId, response);
        return response;
    }

    /** Returns all accounts belonging to the specified customer. */
    @Override
    public List<AccountResponse> getAccountsByCustomer(String customerId) {
        log.debug("Retrieving accounts for customer: {}", customerId);
        return accountRepository.findByCustomerId(customerId).stream()
            .map(accountMapper::toResponse)
            .collect(Collectors.toList());
    }

    /** Updates an account's lifecycle status and publishes the corresponding Kafka event. */
    @Override
    @Transactional
    public AccountResponse updateAccountStatus(String accountId, AccountStatus status) {
        log.info("Updating account {} status to {}", accountId, status);

        Account account = accountRepository.findByAccountId(accountId)
            .orElseThrow(() -> new AccountNotFoundException(accountId, true));

        AccountStatus previousStatus = account.getAccountStatus();
        account.setAccountStatus(status);
        Account updatedAccount = accountRepository.save(account);

        // Evict from cache to force fresh read
        cachePort.evictAccount(accountId);

        // Publish status change event via outbox
        try {
            String payload = objectMapper.writeValueAsString(new java.util.HashMap<String, Object>() {{
                put("accountId", accountId);
                put("previousStatus", previousStatus.name());
                put("newStatus", status.name());
                put("occurredAt", LocalDateTime.now().toString());
            }});
            OutboxEvent outboxEvent = OutboxEvent.builder()
                .aggregateId(accountId)
                .aggregateType("Account")
                .eventType("ACCOUNT_STATUS_CHANGED")
                .payload(payload)
                .status(OutboxStatus.PENDING)
                .build();
            outboxRepository.save(outboxEvent);
        } catch (Exception e) {
            log.error("Failed to create outbox event for status change", e);
        }

        // Publish Kafka events based on the new status
        String customerId = updatedAccount.getCustomer() != null
            ? updatedAccount.getCustomer().getCustomerId() : "UNKNOWN";
        String correlationId = UUID.randomUUID().toString();

        if (status == AccountStatus.ACTIVE) {
            try {
                AccountStatusChangedEvent statusChangedEvent = new AccountStatusChangedEvent(
                    UUID.randomUUID().toString(),
                    "ACCOUNT_STATUS_CHANGED",
                    accountId,
                    customerId,
                    previousStatus.name(),
                    status.name(),
                    "Account status updated to ACTIVE",
                    "SYSTEM",
                    Instant.now(),
                    correlationId,
                    1
                );
                kafkaEventPublisher.publishAccountStatusChangedEvent(statusChangedEvent);
            } catch (Exception e) {
                log.warn("Failed to publish AccountStatusChangedEvent for accountId: {}", accountId, e);
            }
        } else if (status == AccountStatus.SUSPENDED) {
            try {
                AccountSuspendedEvent suspendedEvent = new AccountSuspendedEvent(
                    UUID.randomUUID().toString(),
                    "ACCOUNT_SUSPENDED",
                    accountId,
                    customerId,
                    "Account suspended",
                    "SYSTEM",
                    null,
                    Instant.now(),
                    correlationId,
                    1
                );
                kafkaEventPublisher.publishAccountSuspendedEvent(suspendedEvent);

                AccountStatusChangedEvent statusChangedEvent = new AccountStatusChangedEvent(
                    UUID.randomUUID().toString(),
                    "ACCOUNT_STATUS_CHANGED",
                    accountId,
                    customerId,
                    previousStatus.name(),
                    status.name(),
                    "Account suspended",
                    "SYSTEM",
                    Instant.now(),
                    correlationId,
                    1
                );
                kafkaEventPublisher.publishAccountStatusChangedEvent(statusChangedEvent);
            } catch (Exception e) {
                log.warn("Failed to publish suspension events for accountId: {}", accountId, e);
            }
        } else if (status == AccountStatus.CLOSED) {
            try {
                BigDecimal finalBalance = updatedAccount.getBalance() != null
                    ? updatedAccount.getBalance() : BigDecimal.ZERO;

                AccountClosedEvent closedEvent = new AccountClosedEvent(
                    UUID.randomUUID().toString(),
                    "ACCOUNT_CLOSED",
                    accountId,
                    customerId,
                    "Account closed",
                    "SYSTEM",
                    finalBalance,
                    Instant.now(),
                    correlationId,
                    1
                );
                kafkaEventPublisher.publishAccountClosedEvent(closedEvent);

                AccountStatusChangedEvent statusChangedEvent = new AccountStatusChangedEvent(
                    UUID.randomUUID().toString(),
                    "ACCOUNT_STATUS_CHANGED",
                    accountId,
                    customerId,
                    previousStatus.name(),
                    status.name(),
                    "Account closed",
                    "SYSTEM",
                    Instant.now(),
                    correlationId,
                    1
                );
                kafkaEventPublisher.publishAccountStatusChangedEvent(statusChangedEvent);
            } catch (Exception e) {
                log.warn("Failed to publish closure events for accountId: {}", accountId, e);
            }
        }

        AccountResponse response = accountMapper.toResponse(updatedAccount);
        log.info("Account {} status updated from {} to {}", accountId, previousStatus, status);
        return response;
    }

    /** Returns the current balance for the specified account. */
    @Override
    public BigDecimal getAccountBalance(String accountId) {
        log.debug("Getting balance for account: {}", accountId);
        Account account = accountRepository.findByAccountId(accountId)
            .orElseThrow(() -> new AccountNotFoundException(accountId, true));
        return account.getBalance();
    }

    @Override
    @Transactional
    public void debitAccount(UUID accountId, UUID operationKey, BalanceUpdateRequest request) {
        applyBalanceOperation(accountId, operationKey, request, BalanceOperationType.DEBIT);
    }

    @Override
    @Transactional
    public void creditAccount(UUID accountId, UUID operationKey, BalanceUpdateRequest request) {
        applyBalanceOperation(accountId, operationKey, request, BalanceOperationType.CREDIT);
    }

    private void applyBalanceOperation(UUID accountId, UUID operationKey,
                                       BalanceUpdateRequest request,
                                       BalanceOperationType operationType) {
        String key = operationKey.toString();
        Optional<BalanceOperation> existing = balanceOperationRepository.findByOperationKey(key);
        if (existing.isPresent()) {
            return;
        }

        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }

        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId.toString(), true));

        if (account.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new IllegalStateException("Balance changes require an ACTIVE account");
        }
        if (!account.getCurrency().equalsIgnoreCase(request.currency())) {
            throw new IllegalArgumentException("Currency does not match account currency");
        }

        if (operationType == BalanceOperationType.DEBIT) {
            BigDecimal available = account.getBalance().add(account.getOverdraftLimit());
            if (available.compareTo(request.amount()) < 0) {
                throw new IllegalStateException("Insufficient account balance");
            }
            account.setBalance(account.getBalance().subtract(request.amount()));
        } else {
            account.setBalance(account.getBalance().add(request.amount()));
        }

        accountRepository.save(account);
        balanceOperationRepository.save(BalanceOperation.builder()
                .operationKey(key)
                .accountId(accountId)
                .operationType(operationType)
                .amount(request.amount())
                .currency(request.currency().toUpperCase())
                .transactionReference(request.transactionReference())
                .build());
    }

    /** Creates and persists a new Customer entity from the given account-opening request. */
    private Customer createCustomer(OpenAccountRequest request) {
        Customer customer = Customer.builder()
            .customerId(request.customerId())
            .firstName(request.firstName())
            .lastName(request.lastName())
            .email(request.email())
            .phone(request.phone())
            .dateOfBirth(request.dateOfBirth())
            .nationalId(request.nationalId())
            .address(request.address())
            .kycStatus(KycStatus.PENDING)
            .build();
        return customerRepository.save(customer);
    }

    /** Generates a unique account number, retrying up to the configured maximum attempts. */
    private String generateUniqueAccountNumber() {
        String accountNumber;
        int attempts = 0;
        do {
            accountNumber = generateAccountNumber();
            attempts++;
            if (attempts > MAX_RETRY_ATTEMPTS) {
                throw new RuntimeException("Failed to generate unique account number after " + MAX_RETRY_ATTEMPTS + " attempts");
            }
        } while (accountRepository.existsByAccountNumber(accountNumber));
        return accountNumber;
    }

    /** Generates a random account number with the configured prefix and digit length. */
    private String generateAccountNumber() {
        Random random = new Random();
        StringBuilder sb = new StringBuilder(ACCOUNT_NUMBER_PREFIX);
        for (int i = 0; i < ACCOUNT_NUMBER_DIGITS; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }

    /** Returns the default annual interest rate for the specified account type. */
    private BigDecimal getDefaultInterestRate(AccountType accountType) {
        return switch (accountType) {
            case SAVINGS -> new BigDecimal("0.0350");
            case CHECKING -> new BigDecimal("0.0100");
            case CURRENT -> new BigDecimal("0.0050");
        };
    }

    /** Builds an AccountOpenedEvent from the persisted account entity for outbox publication. */
    private AccountOpenedEvent buildAccountOpenedEvent(Account account) {
        return AccountOpenedEvent.builder()
            .eventId(UUID.randomUUID().toString())
            .accountId(account.getAccountId())
            .accountNumber(account.getAccountNumber())
            .customerId(account.getCustomer().getCustomerId())
            .customerEmail(account.getCustomer().getEmail())
            .customerPhone(account.getCustomer().getPhone())
            .firstName(account.getCustomer().getFirstName())
            .lastName(account.getCustomer().getLastName())
            .accountType(account.getAccountType())
            .accountStatus(account.getAccountStatus())
            .balance(account.getBalance())
            .currency(account.getCurrency())
            .occurredAt(LocalDateTime.now())
            .build();
    }

    /** Serializes the event and saves it to the outbox table to guarantee at-least-once delivery. */
    private void saveOutboxEvent(Account account, AccountOpenedEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            OutboxEvent outboxEvent = OutboxEvent.builder()
                .aggregateId(account.getAccountId())
                .aggregateType("Account")
                .eventType("ACCOUNT_OPENED")
                .payload(payload)
                .status(OutboxStatus.PENDING)
                .build();
            outboxRepository.save(outboxEvent);
            log.debug("Outbox event saved for account: {}", account.getAccountId());
        } catch (Exception e) {
            log.error("Failed to save outbox event for account: {}", account.getAccountId(), e);
            throw new RuntimeException("Failed to save outbox event", e);
        }
    }
}
