package com.pulsepay.transaction.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.transaction.client.AccountServiceClient;
import com.pulsepay.transaction.dto.TransactionRequest;
import com.pulsepay.transaction.dto.TransactionResponse;
import com.pulsepay.transaction.entity.Transaction;
import com.pulsepay.transaction.enums.TransactionStatus;
import com.pulsepay.transaction.enums.TransactionType;
import com.pulsepay.transaction.kafka.producer.TransactionEventPublisher;
import com.pulsepay.transaction.mapper.TransactionMapper;
import com.pulsepay.transaction.repository.OutboxEventRepository;
import com.pulsepay.transaction.repository.TransactionRepository;
import com.pulsepay.transaction.service.IdempotencyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionFlowE2ETest {

    @Mock private TransactionRepository transactionRepository;
    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private IdempotencyService idempotencyService;
    @Mock private TransactionEventPublisher eventPublisher;
    @Mock private TransactionMapper transactionMapper;
    @Mock private AccountServiceClient accountServiceClient;

    private TransactionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new TransactionServiceImpl(
                transactionRepository,
                outboxEventRepository,
                idempotencyService,
                eventPublisher,
                transactionMapper,
                accountServiceClient,
                new ObjectMapper());
    }

    @Test
    void transferDebitCreditAndOutboxFlowCompletes() {
        UUID idempotencyKey = UUID.randomUUID();
        UUID source = UUID.randomUUID();
        UUID target = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();

        when(idempotencyService.getExistingTransaction(idempotencyKey)).thenReturn(Optional.empty());
        when(transactionRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction transaction = invocation.getArgument(0);
            if (transaction.getId() == null) {
                transaction.setId(transactionId);
            }
            return transaction;
        });
        when(transactionMapper.toResponse(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction transaction = invocation.getArgument(0);
            return TransactionResponse.builder()
                    .id(transaction.getId())
                    .status(transaction.getStatus())
                    .build();
        });

        TransactionRequest request = TransactionRequest.builder()
                .idempotencyKey(idempotencyKey)
                .sourceAccountId(source)
                .targetAccountId(target)
                .sourceAccountNumber("ACC-SOURCE")
                .targetAccountNumber("ACC-TARGET")
                .amount(new BigDecimal("100.00"))
                .currency("INR")
                .type(TransactionType.TRANSFER)
                .build();

        TransactionResponse response = service.initiateTransaction(request);

        assertThat(response.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
        verify(accountServiceClient).debitAccount(eq(source), any(UUID.class), any());
        verify(accountServiceClient).creditAccount(eq(target), any(UUID.class), any());
        verify(outboxEventRepository, atLeastOnce()).save(any());
    }

    @Test
    void transferCreditFailureCompensatesSuccessfulSourceDebit() {
        UUID idempotencyKey = UUID.randomUUID();
        UUID source = UUID.randomUUID();
        UUID target = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();

        when(idempotencyService.getExistingTransaction(idempotencyKey)).thenReturn(Optional.empty());
        when(transactionRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction transaction = invocation.getArgument(0);
            if (transaction.getId() == null) {
                transaction.setId(transactionId);
            }
            return transaction;
        });
        doThrow(new RuntimeException("target unavailable"))
                .when(accountServiceClient).creditAccount(eq(target), any(UUID.class), any());
        when(transactionMapper.toResponse(any(Transaction.class))).thenAnswer(invocation ->
                TransactionResponse.builder()
                        .id(((Transaction) invocation.getArgument(0)).getId())
                        .status(((Transaction) invocation.getArgument(0)).getStatus())
                        .build());

        TransactionRequest request = TransactionRequest.builder()
                .idempotencyKey(idempotencyKey)
                .sourceAccountId(source)
                .targetAccountId(target)
                .sourceAccountNumber("ACC-SOURCE")
                .targetAccountNumber("ACC-TARGET")
                .amount(new BigDecimal("100.00"))
                .currency("INR")
                .type(TransactionType.TRANSFER)
                .build();

        TransactionResponse response = service.initiateTransaction(request);

        assertThat(response.getStatus()).isEqualTo(TransactionStatus.FAILED);
        verify(accountServiceClient).creditAccount(eq(source), any(UUID.class), any());
        verify(outboxEventRepository, atLeastOnce()).save(any());
    }
}
