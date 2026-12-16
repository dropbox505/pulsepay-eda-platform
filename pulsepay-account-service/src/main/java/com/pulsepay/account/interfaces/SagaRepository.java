package com.pulsepay.account.interfaces;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

import com.pulsepay.account.entity.AccountSaga;
import com.pulsepay.account.entity.SagaState;

public interface SagaRepository {

    AccountSaga save(AccountSaga saga);

    Optional<AccountSaga> findById(UUID id);

    Optional<AccountSaga> findBySagaId(String sagaId);

    Optional<AccountSaga> findByAccountId(String accountId);

    void updateSagaState(String sagaId, SagaState state);

    List<AccountSaga> findExpired(java.util.Collection<SagaState> states, java.time.LocalDateTime deadline);
}
