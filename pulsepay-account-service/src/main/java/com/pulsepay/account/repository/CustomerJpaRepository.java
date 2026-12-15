package com.pulsepay.account.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pulsepay.account.entity.Customer;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerJpaRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByCustomerId(String customerId);

    Optional<Customer> findByEmail(String email);

    Optional<Customer> findByNationalId(String nationalId);

    Optional<Customer> findByPhone(String phone);

    boolean existsByCustomerId(String customerId);

    boolean existsByEmail(String email);

    boolean existsByNationalId(String nationalId);
}
