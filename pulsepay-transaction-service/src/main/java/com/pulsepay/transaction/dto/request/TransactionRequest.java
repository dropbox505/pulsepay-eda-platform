package com.pulsepay.transaction.dto.request;

import com.pulsepay.transaction.domain.enums.TransactionChannel;
import com.pulsepay.transaction.domain.enums.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Data transfer object carrying all required fields to initiate a financial transaction request.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionRequest {

    @NotNull(message = "Idempotency key is required")
    private UUID idempotencyKey;

    @NotNull(message = "Source account ID is required")
    private UUID sourceAccountId;

    private UUID targetAccountId;

    @NotBlank(message = "Source account number is required")
    private String sourceAccountNumber;

    private String targetAccountNumber;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    private BigDecimal amount;

    @Builder.Default
    private String currency = "INR";

    @NotNull(message = "Transaction type is required")
    private TransactionType type;

    private String description;

    @Builder.Default
    private TransactionChannel channel = TransactionChannel.API;

    private Instant scheduledAt;

    private String metadata;
}
