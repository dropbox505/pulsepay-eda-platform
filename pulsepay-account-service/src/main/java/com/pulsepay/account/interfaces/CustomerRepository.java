package com.pulsepay.account.interfaces;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.pulsepay.account.entity.Customer;

public interface CustomerRepository {

    Customer save(Customer customer);

    Optional<Customer> findById(UUID id);

    Optional<Customer> findByCustomerId(String customerId);

    Optional<Customer> findByEmail(String email);

    Optional<Customer> findByNationalId(String nationalId);

    Optional<Customer> findByPhone(String phone);

    List<Customer> findAll();

    boolean existsByCustomerId(String customerId);

    boolean existsByEmail(String email);

    boolean existsByNationalId(String nationalId);

    void deleteById(UUID id);
}
