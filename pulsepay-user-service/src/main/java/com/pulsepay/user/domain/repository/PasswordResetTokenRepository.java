package com.pulsepay.user.domain.repository;

import com.pulsepay.user.domain.entity.PasswordResetToken;
import com.pulsepay.user.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * JPA repository for password reset token persistence and bulk invalidation operations.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, String> {
    /** Finds a password reset token entity by its token string value. */
    Optional<PasswordResetToken> findByToken(String token);

    /** Marks all unused password reset tokens for the given user as used. */
    @Modifying
    @Query("UPDATE PasswordResetToken t SET t.used = true WHERE t.user = :user AND t.used = false")
    void invalidateAllByUser(User user);

    /** Deletes all password reset tokens that have been used or have passed their expiry time. */
    @Modifying
    @Query("DELETE FROM PasswordResetToken t WHERE t.used = true OR t.expiresAt < CURRENT_TIMESTAMP")
    void deleteExpiredAndUsed();
}
