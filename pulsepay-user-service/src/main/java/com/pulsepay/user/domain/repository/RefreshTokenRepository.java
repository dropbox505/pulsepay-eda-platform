package com.pulsepay.user.domain.repository;

import com.pulsepay.user.domain.entity.RefreshToken;
import com.pulsepay.user.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * JPA repository for refresh token persistence, revocation, and cleanup operations.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, String> {
    /** Finds a refresh token entity by its token string value. */
    Optional<RefreshToken> findByToken(String token);

    /** Revokes all active refresh tokens belonging to the given user. */
    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.revoked = true WHERE rt.user = :user AND rt.revoked = false")
    void revokeAllByUser(User user);

    /** Deletes all refresh tokens that have been revoked or have passed their expiry time. */
    @Modifying
    @Query("DELETE FROM RefreshToken rt WHERE rt.revoked = true OR rt.expiresAt < CURRENT_TIMESTAMP")
    void deleteExpiredAndRevoked();
}
