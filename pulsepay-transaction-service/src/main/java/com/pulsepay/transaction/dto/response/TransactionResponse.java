package com.pulsepay.transaction.dto.response;

import com.pulsepay.transaction.domain.enums.TransactionChannel;
import com.pulsepay.transaction.domain.enums.TransactionStatus;
import com.pulsepay.transaction.domain.enums.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Data transfer object representing the full details of a transaction returned to API consumers.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionResponse {

    private UUID id;
    private UUID idempotencyKey;
    private String referenceNumber;
    private UUID sourceAccountId;
    private UUID targetAccountId;
    private String sourceAccountNumber;
    private String targetAccountNumber;
    private BigDecimal amount;
    private String currency;
    private BigDecimal feeAmount;
    private TransactionType type;
    private TransactionStatus status;
    private String statusMessage;
    private String description;
    private String failureReason;
    private TransactionChannel channel;
    private UUID correlationId;
    private UUID bulkTransactionId;
    private Instant initiatedAt;
    private Instant processedAt;
    private Instant completedAt;
    private Instant scheduledAt;
    private Instant createdAt;
    private Instant updatedAt;
}
