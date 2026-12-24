package com.pulsepay.account.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import com.pulsepay.account.entity.Account;
import com.pulsepay.account.entity.AccountStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AccountJpaRepository extends JpaRepository<Account, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.accountId = :accountId")
    Optional<Account> findByIdForUpdate(@Param("accountId") String accountId);

    Optional<Account> findByAccountId(String accountId);

    Optional<Account> findByAccountNumber(String accountNumber);

    @Query("SELECT a FROM Account a WHERE a.customer.customerId = :customerId")
    List<Account> findByCustomer_CustomerId(@Param("customerId") String customerId);

    List<Account> findByAccountStatus(AccountStatus accountStatus);

    boolean existsByAccountId(String accountId);

    boolean existsByAccountNumber(String accountNumber);

    @Query("SELECT a FROM Account a JOIN FETCH a.customer WHERE a.accountId = :accountId")
    Optional<Account> findByAccountIdWithCustomer(@Param("accountId") String accountId);
}
