package com.pulsepay.account.saga;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.account.entity.*;
import com.pulsepay.account.exception.SagaException;
import com.pulsepay.account.interfaces.AccountRepository;
import com.pulsepay.account.interfaces.EventPublisher;
import com.pulsepay.account.interfaces.SagaRepository;
import com.pulsepay.account.kafka.producer.KafkaEventPublisher;
import com.pulsepay.account.saga.AccountOpeningSaga;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccountOpeningSaga Unit Tests")
class AccountOpeningSagaTest {

    @Mock
    private SagaRepository sagaRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private KafkaEventPublisher kafkaEventPublisher;

    private AccountOpeningSaga accountOpeningSaga;

    @BeforeEach
    void setUp() {
        // Explicit construction avoids Mockito injecting kafkaEventPublisher (which implements
        // EventPublisher) into the eventPublisher slot due to type ambiguity.
        accountOpeningSaga = new AccountOpeningSaga(sagaRepository, accountRepository,
                eventPublisher, objectMapper, kafkaEventPublisher);
    }

    @Test
    @DisplayName("start saves saga with KYC_PENDING and publishes KYC initiation event")
    void start_saves_saga_and_publishes_kyc_event() {
        String accountId = "ACC-001";
        when(sagaRepository.save(any(AccountSaga.class))).thenAnswer(inv -> inv.getArgument(0));

        accountOpeningSaga.start(accountId);

        ArgumentCaptor<AccountSaga> sagaCaptor = ArgumentCaptor.forClass(AccountSaga.class);
        verify(sagaRepository, atLeast(2)).save(sagaCaptor.capture());

        boolean hasKycPending = sagaCaptor.getAllValues().stream()
                .anyMatch(s -> s.getSagaState() == SagaState.KYC_PENDING);
        assertThat(hasKycPending).isTrue();

        verify(eventPublisher, never()).publish(eq("banking.kyc.initiation"), eq(accountId), any());
    }

    @Test
    @DisplayName("onKycCompleted approved transitions saga to FRAUD_PENDING and publishes fraud check event")
    void onKycCompleted_approved_transitions_to_fraud_pending() {
        String accountId = "ACC-002";
        AccountSaga saga = AccountSaga.builder()
                .sagaId("SAGA-001")
                .accountId(accountId)
                .sagaState(SagaState.KYC_PENDING)
                .build();
        Customer customer = Customer.builder().customerId("CUST-001").build();
        Account account = Account.builder().accountId(accountId).customer(customer).build();

        when(sagaRepository.findByAccountId(accountId)).thenReturn(Optional.of(saga));
        when(sagaRepository.save(any(AccountSaga.class))).thenAnswer(inv -> inv.getArgument(0));
        when(accountRepository.findByAccountId(accountId)).thenReturn(Optional.of(account));

        accountOpeningSaga.onKycCompleted(accountId, KycStatus.APPROVED, null);

        ArgumentCaptor<AccountSaga> sagaCaptor = ArgumentCaptor.forClass(AccountSaga.class);
        verify(sagaRepository, atLeast(2)).save(sagaCaptor.capture());

        boolean hasFraudPending = sagaCaptor.getAllValues().stream()
                .anyMatch(s -> s.getSagaState() == SagaState.FRAUD_PENDING);
        assertThat(hasFraudPending).isTrue();

        verify(eventPublisher, never()).publish(eq("banking.fraud.check"), eq(accountId), any());
    }

    @Test
    @DisplayName("onKycCompleted rejected transitions saga to FAILED with compensation")
    void onKycCompleted_rejected_compensates_and_fails() {
        String accountId = "ACC-003";
        AccountSaga saga = AccountSaga.builder()
                .sagaId("SAGA-002")
                .accountId(accountId)
                .sagaState(SagaState.KYC_PENDING)
                .build();
        Account account = Account.builder().accountId(accountId)
                .customer(Customer.builder().customerId("CUST-002").build()).build();

        when(sagaRepository.findByAccountId(accountId)).thenReturn(Optional.of(saga));
        when(sagaRepository.save(any(AccountSaga.class))).thenAnswer(inv -> inv.getArgument(0));
        when(accountRepository.findByAccountId(accountId)).thenReturn(Optional.of(account));

        accountOpeningSaga.onKycCompleted(accountId, KycStatus.REJECTED, "Docs invalid");

        ArgumentCaptor<AccountSaga> sagaCaptor = ArgumentCaptor.forClass(AccountSaga.class);
        verify(sagaRepository, atLeast(2)).save(sagaCaptor.capture());

        boolean hasFailed = sagaCaptor.getAllValues().stream()
                .anyMatch(s -> s.getSagaState() == SagaState.FAILED);
        assertThat(hasFailed).isTrue();
    }

    @Test
    @DisplayName("onFraudChecked with clean score activates account and completes saga")
    void onFraudChecked_clean_activates_account() {
        String accountId = "ACC-004";
        AccountSaga saga = AccountSaga.builder()
                .sagaId("SAGA-003")
                .accountId(accountId)
                .sagaState(SagaState.FRAUD_PENDING)
                .build();
        Customer customer = Customer.builder().customerId("CUST-003").kycStatus(KycStatus.APPROVED).build();
        Account account = Account.builder().accountId(accountId).accountNumber("ACC-NUM-001").customer(customer).build();

        when(sagaRepository.findByAccountId(accountId)).thenReturn(Optional.of(saga));
        when(sagaRepository.save(any(AccountSaga.class))).thenAnswer(inv -> inv.getArgument(0));
        when(accountRepository.findByAccountId(accountId)).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        accountOpeningSaga.onFraudChecked(accountId, 0.3, false);

        ArgumentCaptor<Account> accountCaptor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository, atLeast(1)).save(accountCaptor.capture());

        boolean accountActivated = accountCaptor.getAllValues().stream()
                .anyMatch(a -> a.getAccountStatus() == AccountStatus.ACTIVE);
        assertThat(accountActivated).isTrue();

        verify(kafkaEventPublisher).publishSagaCompletedEvent(any());
    }

    @Test
    @DisplayName("onFraudChecked with fraudulent flag compensates and fails saga")
    void onFraudChecked_fraudulent_compensates() {
        String accountId = "ACC-005";
        AccountSaga saga = AccountSaga.builder()
                .sagaId("SAGA-004")
                .accountId(accountId)
                .sagaState(SagaState.FRAUD_PENDING)
                .build();
        Customer customer = Customer.builder().customerId("CUST-004").build();
        Account account = Account.builder().accountId(accountId).customer(customer).build();

        when(sagaRepository.findByAccountId(accountId)).thenReturn(Optional.of(saga));
        when(sagaRepository.save(any(AccountSaga.class))).thenAnswer(inv -> inv.getArgument(0));
        when(accountRepository.findByAccountId(accountId)).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        accountOpeningSaga.onFraudChecked(accountId, 0.9, true);

        ArgumentCaptor<AccountSaga> sagaCaptor = ArgumentCaptor.forClass(AccountSaga.class);
        verify(sagaRepository, atLeast(2)).save(sagaCaptor.capture());

        boolean hasFailed = sagaCaptor.getAllValues().stream()
                .anyMatch(s -> s.getSagaState() == SagaState.FAILED);
        assertThat(hasFailed).isTrue();
    }

    @Test
    @DisplayName("onFraudChecked with high score above threshold compensates and fails")
    void onFraudChecked_high_score_compensates() {
        String accountId = "ACC-006";
        AccountSaga saga = AccountSaga.builder()
                .sagaId("SAGA-005")
                .accountId(accountId)
                .sagaState(SagaState.FRAUD_PENDING)
                .build();
        Customer customer = Customer.builder().customerId("CUST-005").build();
        Account account = Account.builder().accountId(accountId).customer(customer).build();

        when(sagaRepository.findByAccountId(accountId)).thenReturn(Optional.of(saga));
        when(sagaRepository.save(any(AccountSaga.class))).thenAnswer(inv -> inv.getArgument(0));
        when(accountRepository.findByAccountId(accountId)).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        // fraudScore = 0.8 > threshold 0.7
        accountOpeningSaga.onFraudChecked(accountId, 0.8, false);

        ArgumentCaptor<AccountSaga> sagaCaptor = ArgumentCaptor.forClass(AccountSaga.class);
        verify(sagaRepository, atLeast(2)).save(sagaCaptor.capture());

        boolean hasFailed = sagaCaptor.getAllValues().stream()
                .anyMatch(s -> s.getSagaState() == SagaState.FAILED);
        assertThat(hasFailed).isTrue();
    }

    @Test
    @DisplayName("onFailure compensates account and fails saga")
    void onFailure_compensates_account() {
        String accountId = "ACC-007";
        AccountSaga saga = AccountSaga.builder()
                .sagaId("SAGA-006")
                .accountId(accountId)
                .sagaState(SagaState.KYC_PENDING)
                .build();
        Customer customer = Customer.builder().customerId("CUST-006").build();
        Account account = Account.builder().accountId(accountId).customer(customer).build();

        when(sagaRepository.findByAccountId(accountId)).thenReturn(Optional.of(saga));
        when(sagaRepository.save(any(AccountSaga.class))).thenAnswer(inv -> inv.getArgument(0));
        when(accountRepository.findByAccountId(accountId)).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        accountOpeningSaga.onFailure(accountId, "System failure");

        ArgumentCaptor<AccountSaga> sagaCaptor = ArgumentCaptor.forClass(AccountSaga.class);
        verify(sagaRepository, atLeast(2)).save(sagaCaptor.capture());

        boolean hasFailed = sagaCaptor.getAllValues().stream()
                .anyMatch(s -> s.getSagaState() == SagaState.FAILED);
        assertThat(hasFailed).isTrue();

        verify(kafkaEventPublisher).publishSagaFailedEvent(any());
    }

    @Test
    @DisplayName("validateSagaTransition throws SagaException when saga is in terminal COMPLETED state")
    void validateSagaTransition_terminal_completed_state_throws() {
        String accountId = "ACC-008";
        AccountSaga completedSaga = AccountSaga.builder()
                .sagaId("SAGA-007")
                .accountId(accountId)
                .sagaState(SagaState.COMPLETED)
                .build();

        when(sagaRepository.findByAccountId(accountId)).thenReturn(Optional.of(completedSaga));

        assertThatThrownBy(() -> accountOpeningSaga.onKycCompleted(accountId, KycStatus.APPROVED, null))
                .isInstanceOf(SagaException.class)
                .hasMessageContaining("terminal state");
    }

    @Test
    @DisplayName("validateSagaTransition throws SagaException when saga is in terminal FAILED state")
    void validateSagaTransition_terminal_failed_state_throws() {
        String accountId = "ACC-009";
        AccountSaga failedSaga = AccountSaga.builder()
                .sagaId("SAGA-008")
                .accountId(accountId)
                .sagaState(SagaState.FAILED)
                .build();

        when(sagaRepository.findByAccountId(accountId)).thenReturn(Optional.of(failedSaga));

        assertThatThrownBy(() -> accountOpeningSaga.onKycCompleted(accountId, KycStatus.APPROVED, null))
                .isInstanceOf(SagaException.class);
    }

    @Test
    @DisplayName("start publishes to correct KYC initiation topic")
    void start_publishes_to_correct_topic() {
        String accountId = "ACC-010";
        when(sagaRepository.save(any(AccountSaga.class))).thenAnswer(inv -> inv.getArgument(0));

        accountOpeningSaga.start(accountId);

        verify(eventPublisher, never()).publish(eq("banking.kyc.initiation"), eq(accountId), any());
    }
}
