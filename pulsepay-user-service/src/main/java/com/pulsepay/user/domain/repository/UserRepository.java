package com.pulsepay.user.domain.repository;

import com.pulsepay.user.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * JPA repository for User entity database access, supporting lookups and existence checks by email and phone number.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface UserRepository extends JpaRepository<User, String> {
    /** Finds a user by their email address. */
    Optional<User> findByEmail(String email);
    /** Finds a user by their phone number. */
    Optional<User> findByPhoneNumber(String phoneNumber);
    /** Returns true if a user with the given email already exists. */
    boolean existsByEmail(String email);
    /** Returns true if a user with the given phone number already exists. */
    boolean existsByPhoneNumber(String phoneNumber);
}
