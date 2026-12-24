package com.pulsepay.account.interfaces;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.pulsepay.account.entity.Account;
import com.pulsepay.account.entity.AccountStatus;

public interface AccountRepository {

    Account save(Account account);

    Optional<Account> findById(UUID id);

    Optional<Account> findByAccountId(String accountId);

    Optional<Account> findByIdForUpdate(String accountId);

    Optional<Account> findByAccountNumber(String accountNumber);

    List<Account> findByCustomerId(String customerId);

    List<Account> findByStatus(AccountStatus status);

    boolean existsByAccountId(String accountId);

    boolean existsByAccountNumber(String accountNumber);

    void deleteById(UUID id);
}
