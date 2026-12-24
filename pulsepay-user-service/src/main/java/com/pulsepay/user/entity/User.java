package com.pulsepay.user.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

import com.pulsepay.user.enums.UserStatus;

/**
 * JPA entity representing a registered user in the PulsePay platform.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Entity
@Table(name = "users", indexes = {
    @Index(name = "idx_users_email",        columnList = "email"),
    @Index(name = "idx_users_phone_number", columnList = "phone_number")
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class User {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "phone_number", nullable = false, unique = true, length = 20)
    private String phoneNumber;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private UserStatus status;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "phone_verified", nullable = false)
    private boolean phoneVerified;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    /** Generates a UUID primary key, sets timestamps, and defaults status to PENDING_VERIFICATION on first save. */
    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID().toString();
        createdAt = updatedAt = Instant.now();
        if (status == null) status = UserStatus.PENDING_VERIFICATION;
    }

    /** Updates the updatedAt timestamp whenever the entity is modified. */
    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    /** Returns the user's concatenated first and last name. */
    public String getFullName() {
        return firstName + " " + lastName;
    }

    public void setEmail(String email) {
        if (this.email != null && !this.email.equalsIgnoreCase(email)) {
            this.emailVerified = false;
        }
        this.email = email;
    }
}
