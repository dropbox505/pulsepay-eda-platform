package com.pulsepay.user.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity representing a refresh token used for session management and access token rotation.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Entity
@Table(name = "refresh_tokens", indexes = {
    @Index(name = "idx_refresh_tokens_token",   columnList = "token"),
    @Index(name = "idx_refresh_tokens_user_id", columnList = "user_id")
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class RefreshToken {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, unique = true, length = 512)
    private String token;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private boolean revoked;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Generates a UUID primary key and records the creation timestamp before the entity is persisted. */
    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID().toString();
        createdAt = Instant.now();
    }

    /** Returns true if the refresh token's expiry instant has passed. */
    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
