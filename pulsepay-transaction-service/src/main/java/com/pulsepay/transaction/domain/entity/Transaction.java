package com.pulsepay.transaction.domain.entity;

import com.pulsepay.transaction.domain.enums.TransactionChannel;
import com.pulsepay.transaction.domain.enums.TransactionStatus;
import com.pulsepay.transaction.domain.enums.TransactionType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Random;
import java.util.UUID;

/**
 * JPA entity representing a financial transaction domain model including transfer, deposit, and withdrawal data.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Entity
@Table(
    name = "transactions",
    indexes = {
        @Index(name = "idx_tx_source_account", columnList = "source_account_id"),
        @Index(name = "idx_tx_target_account", columnList = "target_account_id"),
        @Index(name = "idx_tx_status", columnList = "status"),
        @Index(name = "idx_tx_idempotency", columnList = "idempotency_key", unique = true),
        @Index(name = "idx_tx_reference", columnList = "reference_number", unique = true),
        @Index(name = "idx_tx_created_at", columnList = "created_at"),
        @Index(name = "idx_tx_bulk_id", columnList = "bulk_transaction_id")
    }
)
@EntityListeners(AuditingEntityListener.class)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Transaction {

    private static final String CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final Random RANDOM = new Random();

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "idempotency_key", unique = true, nullable = false)
    private UUID idempotencyKey;

    @Column(name = "source_account_id", nullable = false)
    private UUID sourceAccountId;

    @Column(name = "target_account_id")
    private UUID targetAccountId;

    @Column(name = "source_account_number", nullable = false, length = 30)
    private String sourceAccountNumber;

    @Column(name = "target_account_number", length = 30)
    private String targetAccountNumber;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(length = 3, nullable = false)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "fee_amount", precision = 15, scale = 2)
    private BigDecimal feeAmount;

    @Column(name = "exchange_rate", precision = 20, scale = 8)
    private BigDecimal exchangeRate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private TransactionStatus status = TransactionStatus.INITIATED;

    @Column(length = 500)
    private String description;

    @Column(name = "reference_number", unique = true, nullable = false, length = 50)
    private String referenceNumber;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "correlation_id")
    private UUID correlationId;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private TransactionChannel channel;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "bulk_transaction_id")
    private UUID bulkTransactionId;

    @Column(name = "initiated_at")
    private Instant initiatedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "retry_count")
    @Builder.Default
    private int retryCount = 0;

    @Column(columnDefinition = "text")
    private String metadata;

    @Version
    private Long version;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Sets default values for initiatedAt, status, referenceNumber, and currency before first persistence. */
    @PrePersist
    void prePersist() {
        if (initiatedAt == null) {
            initiatedAt = Instant.now();
        }
        if (status == null) {
            status = TransactionStatus.INITIATED;
        }
        if (referenceNumber == null) {
            referenceNumber = generateReferenceNumber();
        }
        if (currency == null) {
            currency = "INR";
        }
    }

    /** Generates a unique reference number using a timestamp and random alphanumeric suffix. */
    private String generateReferenceNumber() {
        long timestamp = System.currentTimeMillis();
        StringBuilder suffix = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            suffix.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        }
        return "TXN" + timestamp + suffix;
    }
}
