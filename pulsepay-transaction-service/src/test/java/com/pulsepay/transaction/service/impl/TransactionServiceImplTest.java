package com.pulsepay.transaction.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.transaction.client.AccountServiceClient;
import com.pulsepay.transaction.client.BalanceUpdateRequest;
import com.pulsepay.transaction.dto.TransactionRequest;
import com.pulsepay.transaction.dto.TransactionResponse;
import com.pulsepay.transaction.entity.Transaction;
import com.pulsepay.transaction.enums.TransactionStatus;
import com.pulsepay.transaction.enums.TransactionType;
import com.pulsepay.transaction.exception.InvalidTransactionStateException;
import com.pulsepay.transaction.exception.TransactionNotFoundException;
import com.pulsepay.transaction.kafka.producer.TransactionEventPublisher;
import com.pulsepay.transaction.mapper.TransactionMapper;
import com.pulsepay.transaction.repository.OutboxEventRepository;
import com.pulsepay.transaction.repository.TransactionRepository;
import com.pulsepay.transaction.service.IdempotencyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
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
@DisplayName("TransactionServiceImpl Unit Tests")
class TransactionServiceImplTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private IdempotencyService idempotencyService;

    @Mock
    private TransactionEventPublisher eventPublisher;

    @Mock
    private TransactionMapper transactionMapper;

    @Mock
    private AccountServiceClient accountServiceClient;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private TransactionServiceImpl service;

    private UUID txId;
    private UUID idempotencyKey;
    private UUID sourceAccountId;
    private Transaction baseTransaction;
    private TransactionResponse baseResponse;

    @BeforeEach
    void setUp() throws JsonProcessingException {
        txId = UUID.randomUUID();
        idempotencyKey = UUID.randomUUID();
        sourceAccountId = UUID.randomUUID();

        baseTransaction = Transaction.builder()
                .id(txId)
                .idempotencyKey(idempotencyKey)
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.INITIATED)
                .referenceNumber("TXN1234567890ABC")
                .correlationId(UUID.randomUUID())
                .build();

        baseResponse = TransactionResponse.builder()
                .id(txId)
                .idempotencyKey(idempotencyKey)
                .referenceNumber("TXN1234567890ABC")
                .sourceAccountId(sourceAccountId)
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.COMPLETED)
                .build();

        // lenient: only some tests reach objectMapper (those that call initiateTransaction/reverse)
        lenient().when(objectMapper.writeValueAsString(any())).thenReturn("{}");
    }

    // ======================================================
    // Helper to build a standard TransactionRequest
    // ======================================================

    private TransactionRequest buildRequest(TransactionType type, Instant scheduledAt) {
        return TransactionRequest.builder()
                .idempotencyKey(idempotencyKey)
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .type(type)
                .description("Test transaction")
                .scheduledAt(scheduledAt)
                .build();
    }

    // ======================================================
    // initiateTransaction tests
    // ======================================================

    @Test
    @DisplayName("initiateTransaction_success_newRequest: persists, processes WITHDRAWAL, returns COMPLETED")
    void initiateTransaction_success_newRequest_withdrawal() {
        // given
        TransactionRequest request = buildRequest(TransactionType.WITHDRAWAL, null);
        Transaction completedTx = Transaction.builder()
                .id(txId)
                .idempotencyKey(idempotencyKey)
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.COMPLETED)
                .referenceNumber("TXN1234567890ABC")
                .correlationId(UUID.randomUUID())
                .build();

        when(idempotencyService.getExistingTransaction(idempotencyKey)).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(txId);
                t.setReferenceNumber("TXN1234567890ABC");
            }
            return t;
        });
        when(transactionMapper.toResponse(any(Transaction.class))).thenReturn(baseResponse);

        // when
        TransactionResponse result = service.initiateTransaction(request);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
        verify(idempotencyService).getExistingTransaction(idempotencyKey);
        verify(idempotencyService).store(eq(idempotencyKey), any(UUID.class));
        verify(accountServiceClient).debitAccount(eq(sourceAccountId), any(UUID.class), any(BalanceUpdateRequest.class));
        verify(transactionRepository, atLeastOnce()).save(any(Transaction.class));
    }

    @Test
    @DisplayName("initiateTransaction_success_deposit: calls creditAccount for DEPOSIT type")
    void initiateTransaction_success_deposit_callsCreditAccount() {
        // given
        TransactionRequest request = buildRequest(TransactionType.DEPOSIT, null);

        when(idempotencyService.getExistingTransaction(idempotencyKey)).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(txId);
                t.setReferenceNumber("TXN1234567890ABC");
            }
            return t;
        });
        when(transactionMapper.toResponse(any(Transaction.class))).thenReturn(baseResponse);

        // when
        service.initiateTransaction(request);

        // then
        verify(accountServiceClient).creditAccount(eq(sourceAccountId), any(UUID.class), any(BalanceUpdateRequest.class));
        verify(accountServiceClient, never()).debitAccount(any(), any(), any());
    }

    @Test
    @DisplayName("initiateTransaction_idempotentRequest: returns existing transaction for duplicate key")
    void initiateTransaction_idempotentRequest_returnsExistingTransaction() {
        // given
        TransactionRequest request = buildRequest(TransactionType.WITHDRAWAL, null);

        when(idempotencyService.getExistingTransaction(idempotencyKey)).thenReturn(Optional.of(txId));
        when(transactionRepository.findById(txId)).thenReturn(Optional.of(baseTransaction));
        when(transactionMapper.toResponse(baseTransaction)).thenReturn(baseResponse);

        // when
        TransactionResponse result = service.initiateTransaction(request);

        // then
        assertThat(result).isEqualTo(baseResponse);
        verify(transactionRepository, never()).save(any());
        verify(accountServiceClient, never()).debitAccount(any(), any(), any());
        verify(accountServiceClient, never()).creditAccount(any(), any(), any());
    }

    @Test
    @DisplayName("initiateTransaction_scheduledFuture: sets PENDING status and skips account service calls")
    void initiateTransaction_scheduledFuture_returnsPending() {
        // given
        Instant futureTime = Instant.now().plusSeconds(3600);
        TransactionRequest request = buildRequest(TransactionType.WITHDRAWAL, futureTime);

        Transaction pendingTx = Transaction.builder()
                .id(txId)
                .idempotencyKey(idempotencyKey)
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("500.00"))
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.PENDING)
                .referenceNumber("TXN1234567890ABC")
                .scheduledAt(futureTime)
                .build();

        TransactionResponse pendingResponse = TransactionResponse.builder()
                .id(txId)
                .status(TransactionStatus.PENDING)
                .build();

        when(idempotencyService.getExistingTransaction(idempotencyKey)).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(txId);
                t.setReferenceNumber("TXN1234567890ABC");
            }
            return t;
        });
        when(transactionMapper.toResponse(any(Transaction.class))).thenReturn(pendingResponse);

        // when
        TransactionResponse result = service.initiateTransaction(request);

        // then
        assertThat(result.getStatus()).isEqualTo(TransactionStatus.PENDING);
        verify(accountServiceClient, never()).debitAccount(any(), any(), any());
        verify(accountServiceClient, never()).creditAccount(any(), any(), any());
    }

    @Test
    @DisplayName("initiateTransaction_accountServiceFails: marks transaction as FAILED")
    void initiateTransaction_accountServiceFails_marksAsFailed() {
        // given
        TransactionRequest request = buildRequest(TransactionType.WITHDRAWAL, null);

        TransactionResponse failedResponse = TransactionResponse.builder()
                .id(txId)
                .status(TransactionStatus.FAILED)
                .failureReason("Account service error")
                .build();

        when(idempotencyService.getExistingTransaction(idempotencyKey)).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(txId);
                t.setReferenceNumber("TXN1234567890ABC");
            }
            return t;
        });
        doThrow(new RuntimeException("Account service unavailable"))
                .when(accountServiceClient).debitAccount(any(), any(), any());
        when(transactionMapper.toResponse(any(Transaction.class))).thenReturn(failedResponse);

        // when
        TransactionResponse result = service.initiateTransaction(request);

        // then
        assertThat(result.getStatus()).isEqualTo(TransactionStatus.FAILED);
    }

    // ======================================================
    // getTransaction tests
    // ======================================================

    @Test
    @DisplayName("getTransaction_found: returns mapped response for existing transaction")
    void getTransaction_found_returnsResponse() {
        // given
        when(transactionRepository.findById(txId)).thenReturn(Optional.of(baseTransaction));
        when(transactionMapper.toResponse(baseTransaction)).thenReturn(baseResponse);

        // when
        TransactionResponse result = service.getTransaction(txId);

        // then
        assertThat(result).isEqualTo(baseResponse);
        verify(transactionRepository).findById(txId);
    }

    @Test
    @DisplayName("getTransaction_notFound: throws TransactionNotFoundException")
    void getTransaction_notFound_throwsException() {
        // given
        when(transactionRepository.findById(txId)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> service.getTransaction(txId))
                .isInstanceOf(TransactionNotFoundException.class)
                .hasMessageContaining(txId.toString());
    }

    // ======================================================
    // getTransactionByReference tests
    // ======================================================

    @Test
    @DisplayName("getTransactionByReference_found: returns response for existing reference")
    void getTransactionByReference_found_returnsResponse() {
        // given
        String refNumber = "TXN1234567890ABC";
        when(transactionRepository.findByReferenceNumber(refNumber)).thenReturn(Optional.of(baseTransaction));
        when(transactionMapper.toResponse(baseTransaction)).thenReturn(baseResponse);

        // when
        TransactionResponse result = service.getTransactionByReference(refNumber);

        // then
        assertThat(result).isEqualTo(baseResponse);
    }

    @Test
    @DisplayName("getTransactionByReference_notFound: throws TransactionNotFoundException")
    void getTransactionByReference_notFound_throwsException() {
        // given
        when(transactionRepository.findByReferenceNumber("NONEXISTENT")).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> service.getTransactionByReference("NONEXISTENT"))
                .isInstanceOf(TransactionNotFoundException.class);
    }

    // ======================================================
    // reverseTransaction tests
    // ======================================================

    @Test
    @DisplayName("reverseTransaction_success: reverses COMPLETED WITHDRAWAL, calls creditAccount")
    void reverseTransaction_success_withdrawal_callsCreditAccount() {
        // given
        Transaction completedTx = Transaction.builder()
                .id(txId)
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.COMPLETED)
                .referenceNumber("TXN1234567890ABC")
                .correlationId(UUID.randomUUID())
                .build();

        TransactionResponse reversedResponse = TransactionResponse.builder()
                .id(txId)
                .status(TransactionStatus.REVERSED)
                .build();

        when(transactionRepository.findById(txId)).thenReturn(Optional.of(completedTx));
        when(transactionRepository.save(any(Transaction.class))).thenReturn(completedTx);
        when(transactionMapper.toResponse(any(Transaction.class))).thenReturn(reversedResponse);

        // when
        TransactionResponse result = service.reverseTransaction(txId, "Customer request");

        // then
        assertThat(result.getStatus()).isEqualTo(TransactionStatus.REVERSED);
        verify(accountServiceClient).creditAccount(eq(sourceAccountId), any(UUID.class), any(BalanceUpdateRequest.class));
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    @DisplayName("reverseTransaction_notCompleted: throws InvalidTransactionStateException")
    void reverseTransaction_notCompleted_throwsException() {
        // given
        Transaction initiatedTx = Transaction.builder()
                .id(txId)
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("500.00"))
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.INITIATED)  // Not COMPLETED
                .referenceNumber("TXN1234567890ABC")
                .build();

        when(transactionRepository.findById(txId)).thenReturn(Optional.of(initiatedTx));

        // when / then
        assertThatThrownBy(() -> service.reverseTransaction(txId, "Test reason"))
                .isInstanceOf(InvalidTransactionStateException.class)
                .hasMessageContaining("INITIATED");
    }

    @Test
    @DisplayName("reverseTransaction: reverses COMPLETED DEPOSIT, calls debitAccount")
    void reverseTransaction_deposit_callsDebitAccount() {
        // given
        Transaction completedDeposit = Transaction.builder()
                .id(txId)
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("1000.00"))
                .currency("INR")
                .type(TransactionType.DEPOSIT)
                .status(TransactionStatus.COMPLETED)
                .referenceNumber("TXN_DEP_001")
                .correlationId(UUID.randomUUID())
                .build();

        TransactionResponse reversedResponse = TransactionResponse.builder()
                .id(txId).status(TransactionStatus.REVERSED).build();

        when(transactionRepository.findById(txId)).thenReturn(Optional.of(completedDeposit));
        when(transactionRepository.save(any(Transaction.class))).thenReturn(completedDeposit);
        when(transactionMapper.toResponse(any())).thenReturn(reversedResponse);

        // when
        service.reverseTransaction(txId, "Reversal");

        // then
        verify(accountServiceClient).debitAccount(eq(sourceAccountId), any(UUID.class), any(BalanceUpdateRequest.class));
        verify(accountServiceClient, never()).creditAccount(any(), any(), any());
    }

    @Test
    @DisplayName("reverseTransaction_notFound: throws TransactionNotFoundException")
    void reverseTransaction_notFound_throwsException() {
        // given
        when(transactionRepository.findById(txId)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> service.reverseTransaction(txId, "Any reason"))
                .isInstanceOf(TransactionNotFoundException.class);
    }

    // ======================================================
    // processScheduledTransactions tests
    // ======================================================

    @Test
    @DisplayName("processScheduledTransactions_noScheduled: does nothing when no pending transactions")
    void processScheduledTransactions_noScheduled_doesNothing() {
        // given
        when(transactionRepository.findByStatusAndScheduledAtBefore(
                eq(TransactionStatus.PENDING), any(Instant.class)))
                .thenReturn(List.of());

        // when
        service.processScheduledTransactions();

        // then
        verify(accountServiceClient, never()).debitAccount(any(), any(), any());
        verify(accountServiceClient, never()).creditAccount(any(), any(), any());
    }

    @Test
    @DisplayName("processScheduledTransactions_withScheduled: processes each pending transaction")
    void processScheduledTransactions_withScheduled_processesThem() {
        // given
        Transaction pendingTx = Transaction.builder()
                .id(UUID.randomUUID())
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("200.00"))
                .currency("INR")
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.PENDING)
                .referenceNumber("TXN_SCHED_001")
                .correlationId(UUID.randomUUID())
                .build();

        when(transactionRepository.findByStatusAndScheduledAtBefore(
                eq(TransactionStatus.PENDING), any(Instant.class)))
                .thenReturn(List.of(pendingTx));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        // when
        service.processScheduledTransactions();

        // then
        verify(accountServiceClient).debitAccount(eq(sourceAccountId), any(UUID.class), any(BalanceUpdateRequest.class));
    }

    // ======================================================
    // Additional initiateTransaction tests
    // ======================================================

    @Test
    @DisplayName("initiateTransaction_outboxSaved: outboxEventRepository.save() is called after transaction is initiated")
    void initiateTransaction_outboxSaved_outboxEventPersisted() {
        // given
        TransactionRequest request = buildRequest(TransactionType.WITHDRAWAL, null);

        when(idempotencyService.getExistingTransaction(idempotencyKey)).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(txId);
                t.setReferenceNumber("TXN1234567890ABC");
            }
            return t;
        });
        when(transactionMapper.toResponse(any(Transaction.class))).thenReturn(baseResponse);

        // when
        service.initiateTransaction(request);

        // then - at least one outbox event must be persisted (INITIATED and COMPLETED events)
        verify(outboxEventRepository, atLeastOnce()).save(any());
    }

    @Test
    @DisplayName("initiateTransaction_transferType: TRANSFER debits source and credits target account")
    void initiateTransaction_transferType_callsBothDebitAndCredit() {
        // given
        UUID targetAccountId = UUID.randomUUID();
        TransactionRequest request = TransactionRequest.builder()
                .idempotencyKey(idempotencyKey)
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .targetAccountId(targetAccountId)
                .targetAccountNumber("ACC9876543210")
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .type(TransactionType.TRANSFER)
                .description("Transfer test")
                .build();

        when(idempotencyService.getExistingTransaction(idempotencyKey)).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(txId);
                t.setReferenceNumber("TXN_TRANSFER_001");
            }
            return t;
        });
        when(transactionMapper.toResponse(any(Transaction.class))).thenReturn(baseResponse);

        // when
        service.initiateTransaction(request);

        // then
        verify(accountServiceClient).debitAccount(eq(sourceAccountId), any(UUID.class), any(BalanceUpdateRequest.class));
        verify(accountServiceClient).creditAccount(eq(targetAccountId), any(UUID.class), any(BalanceUpdateRequest.class));
    }

    // ======================================================
    // Additional reverseTransaction tests
    // ======================================================

    @Test
    @DisplayName("reverseTransaction_alreadyReversed: throws InvalidTransactionStateException for REVERSED status")
    void reverseTransaction_alreadyReversed_throwsException() {
        // given
        Transaction reversedTx = Transaction.builder()
                .id(txId)
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1234567890")
                .amount(new BigDecimal("500.00"))
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.REVERSED)
                .referenceNumber("TXN_REV_001")
                .build();

        when(transactionRepository.findById(txId)).thenReturn(Optional.of(reversedTx));

        // when / then
        assertThatThrownBy(() -> service.reverseTransaction(txId, "Second reversal attempt"))
                .isInstanceOf(InvalidTransactionStateException.class)
                .hasMessageContaining("REVERSED");
    }

    // ======================================================
    // Additional processScheduledTransactions tests
    // ======================================================

    @Test
    @DisplayName("processScheduledTransactions_exceptionInOne: other transactions are still processed when one fails")
    void processScheduledTransactions_exceptionInOne_othersStillProcessed() {
        // given
        UUID otherSourceId = UUID.randomUUID();

        Transaction failingTx = Transaction.builder()
                .id(UUID.randomUUID())
                .sourceAccountId(sourceAccountId)
                .sourceAccountNumber("ACC1111111111")
                .amount(new BigDecimal("100.00"))
                .currency("INR")
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.PENDING)
                .referenceNumber("TXN_FAIL_001")
                .correlationId(UUID.randomUUID())
                .build();

        Transaction successfulTx = Transaction.builder()
                .id(UUID.randomUUID())
                .sourceAccountId(otherSourceId)
                .sourceAccountNumber("ACC2222222222")
                .amount(new BigDecimal("200.00"))
                .currency("INR")
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.PENDING)
                .referenceNumber("TXN_SUCCESS_001")
                .correlationId(UUID.randomUUID())
                .build();

        when(transactionRepository.findByStatusAndScheduledAtBefore(
                eq(TransactionStatus.PENDING), any(Instant.class)))
                .thenReturn(List.of(failingTx, successfulTx));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        // first tx fails, second proceeds normally
        doThrow(new RuntimeException("Service temporarily down"))
                .when(accountServiceClient).debitAccount(eq(sourceAccountId), any(UUID.class), any());

        // when - must not throw even if one tx fails
        service.processScheduledTransactions();

        // then - both transactions were attempted
        verify(accountServiceClient, times(2)).debitAccount(any(), any(), any());
    }

    // ======================================================
    // Additional getAccountTransactions tests
    // ======================================================

    @Test
    @DisplayName("getAccountTransactions: returns paginated page of transactions for the given account")
    void getAccountTransactions_returnsPage() {
        // given
        org.springframework.data.domain.Pageable pageable =
                org.springframework.data.domain.PageRequest.of(0, 10);
        org.springframework.data.domain.Page<Transaction> txPage =
                new org.springframework.data.domain.PageImpl<>(List.of(baseTransaction));

        when(transactionRepository.findBySourceAccountIdOrTargetAccountIdOrderByCreatedAtDesc(
                eq(sourceAccountId), eq(sourceAccountId), eq(pageable)))
                .thenReturn(txPage);
        when(transactionMapper.toResponse(baseTransaction)).thenReturn(baseResponse);

        // when
        org.springframework.data.domain.Page<TransactionResponse> result =
                service.getAccountTransactions(sourceAccountId, pageable);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0)).isEqualTo(baseResponse);
    }
}
