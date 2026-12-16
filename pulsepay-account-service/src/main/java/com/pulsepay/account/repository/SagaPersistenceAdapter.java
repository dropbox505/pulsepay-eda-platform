package com.pulsepay.account.repository;

import com.pulsepay.account.entity.AccountSaga;
import com.pulsepay.account.entity.SagaState;
import com.pulsepay.account.interfaces.SagaRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class SagaPersistenceAdapter implements SagaRepository {

    private final SagaJpaRepository jpaRepository;

    @Override
    public AccountSaga save(AccountSaga saga) {
        return jpaRepository.save(saga);
    }

    @Override
    public Optional<AccountSaga> findById(UUID id) {
        return jpaRepository.findById(id);
    }

    @Override
    public Optional<AccountSaga> findBySagaId(String sagaId) {
        return jpaRepository.findBySagaId(sagaId);
    }

    @Override
    public Optional<AccountSaga> findByAccountId(String accountId) {
        return jpaRepository.findByAccountId(accountId);
    }

    @Override
    public void updateSagaState(String sagaId, SagaState state) {
        jpaRepository.updateSagaState(sagaId, state);
    }

    @Override
    public java.util.List<AccountSaga> findExpired(
            java.util.Collection<SagaState> states, java.time.LocalDateTime deadline) {
        return jpaRepository.findBySagaStateInAndDeadlineAtBefore(states, deadline);
    }
}
