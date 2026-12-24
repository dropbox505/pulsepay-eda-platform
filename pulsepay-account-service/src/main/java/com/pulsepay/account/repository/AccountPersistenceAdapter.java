package com.pulsepay.account.repository;

import com.pulsepay.account.entity.Account;
import com.pulsepay.account.entity.AccountStatus;
import com.pulsepay.account.interfaces.AccountRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AccountPersistenceAdapter implements AccountRepository {

    private final AccountJpaRepository jpaRepository;

    @Override
    public Account save(Account account) {
        return jpaRepository.save(account);
    }

    @Override
    public Optional<Account> findById(UUID id) {
        return jpaRepository.findById(id);
    }

    @Override
    public Optional<Account> findByIdForUpdate(String accountId) {
        return jpaRepository.findByIdForUpdate(accountId);
    }

    @Override
    public Optional<Account> findByAccountId(String accountId) {
        return jpaRepository.findByAccountIdWithCustomer(accountId);
    }

    @Override
    public Optional<Account> findByAccountNumber(String accountNumber) {
        return jpaRepository.findByAccountNumber(accountNumber);
    }

    @Override
    public List<Account> findByCustomerId(String customerId) {
        return jpaRepository.findByCustomer_CustomerId(customerId);
    }

    @Override
    public List<Account> findByStatus(AccountStatus status) {
        return jpaRepository.findByAccountStatus(status);
    }

    @Override
    public boolean existsByAccountId(String accountId) {
        return jpaRepository.existsByAccountId(accountId);
    }

    @Override
    public boolean existsByAccountNumber(String accountNumber) {
        return jpaRepository.existsByAccountNumber(accountNumber);
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }
}
