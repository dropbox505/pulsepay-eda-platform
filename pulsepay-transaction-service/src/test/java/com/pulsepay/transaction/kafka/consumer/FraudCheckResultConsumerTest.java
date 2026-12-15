package com.pulsepay.transaction.kafka.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.transaction.domain.entity.Transaction;
import com.pulsepay.transaction.domain.enums.TransactionStatus;
import com.pulsepay.transaction.domain.enums.TransactionType;
import com.pulsepay.transaction.event.TransactionFailedEvent;
import com.pulsepay.transaction.kafka.producer.TransactionEventPublisher;
import com.pulsepay.transaction.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FraudCheckResultConsumerTest {

    @Mock
    TransactionRepository transactionRepository;

    @Mock
    TransactionEventPublisher eventPublisher;

    @Spy
    ObjectMapper objectMapper;

    @InjectMocks
    FraudCheckResultConsumer consumer;

    @Test
    void onFraudCheckResult_not_fraudulent_returns_early() {
        String payload = "{\"fraudulent\":false}";
        String key = UUID.randomUUID().toString();

        consumer.onFraudCheckResult(payload, key);

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void onFraudCheckResult_transaction_not_found_returns() {
        String payload = "{\"fraudulent\":true}";
        UUID txnId = UUID.randomUUID();
        when(transactionRepository.findById(txnId)).thenReturn(Optional.empty());

        consumer.onFraudCheckResult(payload, txnId.toString());

        verify(transactionRepository).findById(txnId);
        verify(transactionRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void onFraudCheckResult_terminal_state_skips() {
        String payload = "{\"fraudulent\":true}";
        UUID txnId = UUID.randomUUID();
        Transaction tx = Transaction.builder()
                .id(txnId)
                .status(TransactionStatus.COMPLETED)
                .amount(BigDecimal.TEN)
                .type(TransactionType.TRANSFER)
                .referenceNumber("TXN001")
                .build();
        when(transactionRepository.findById(txnId)).thenReturn(Optional.of(tx));

        consumer.onFraudCheckResult(payload, txnId.toString());

        verify(transactionRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void onFraudCheckResult_pending_marks_failed() {
        String payload = "{\"fraudulent\":true}";
        UUID txnId = UUID.randomUUID();
        Transaction tx = Transaction.builder()
                .id(txnId)
                .status(TransactionStatus.PENDING)
                .amount(BigDecimal.TEN)
                .type(TransactionType.TRANSFER)
                .referenceNumber("TXN001")
                .sourceAccountId(UUID.randomUUID())
                .build();
        when(transactionRepository.findById(txnId)).thenReturn(Optional.of(tx));

        consumer.onFraudCheckResult(payload, txnId.toString());

        assertThat(tx.getStatus()).isEqualTo(TransactionStatus.FAILED);
        verify(transactionRepository).save(tx);
        verify(eventPublisher).publishTransactionFailed(any(TransactionFailedEvent.class));
    }

    @Test
    void onFraudCheckResult_includes_reason_from_payload() {
        String payload = "{\"fraudulent\":true,\"reason\":\"Manual review flagged\"}";
        UUID txnId = UUID.randomUUID();
        Transaction tx = Transaction.builder()
                .id(txnId)
                .status(TransactionStatus.PENDING)
                .amount(BigDecimal.TEN)
                .type(TransactionType.TRANSFER)
                .referenceNumber("TXN001")
                .sourceAccountId(UUID.randomUUID())
                .build();
        when(transactionRepository.findById(txnId)).thenReturn(Optional.of(tx));

        consumer.onFraudCheckResult(payload, txnId.toString());

        assertThat(tx.getFailureReason()).isEqualTo("Manual review flagged");
    }

    @Test
    void onFraudCheckResult_exception_logged_no_throw() throws Exception {
        String key = UUID.randomUUID().toString();
        // Pass malformed JSON that will throw during parse
        String payload = "INVALID JSON {{{";

        // Should not throw, just log
        consumer.onFraudCheckResult(payload, key);

        verifyNoInteractions(transactionRepository);
        verifyNoInteractions(eventPublisher);
    }
}
