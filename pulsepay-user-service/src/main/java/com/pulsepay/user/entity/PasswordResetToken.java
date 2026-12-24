package com.pulsepay.user.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity representing a one-time password reset token linked to a user account.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Entity
@Table(name = "password_reset_tokens", indexes = {
    @Index(name = "idx_password_reset_tokens_token",   columnList = "token"),
    @Index(name = "idx_password_reset_tokens_user_id", columnList = "user_id")
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class PasswordResetToken {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "token", nullable = false, unique = true, length = 512)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private boolean used;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Generates a UUID primary key and sets the creation timestamp before the entity is persisted. */
    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID().toString();
        createdAt = Instant.now();
    }

    /** Returns true if the token's expiry instant has passed. */
    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
