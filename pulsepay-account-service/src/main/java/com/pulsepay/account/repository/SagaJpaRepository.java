package com.pulsepay.account.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.pulsepay.account.entity.AccountSaga;
import com.pulsepay.account.entity.SagaState;

import java.util.Optional;
import java.util.List;
import java.time.LocalDateTime;
import java.util.UUID;

@Repository
public interface SagaJpaRepository extends JpaRepository<AccountSaga, UUID> {

    Optional<AccountSaga> findBySagaId(String sagaId);

    Optional<AccountSaga> findByAccountId(String accountId);

    List<AccountSaga> findBySagaStateInAndDeadlineAtBefore(
            java.util.Collection<SagaState> states, LocalDateTime deadline);

    @Modifying
    @Query("UPDATE AccountSaga s SET s.sagaState = :state WHERE s.sagaId = :sagaId")
    void updateSagaState(@Param("sagaId") String sagaId, @Param("state") SagaState state);
}
