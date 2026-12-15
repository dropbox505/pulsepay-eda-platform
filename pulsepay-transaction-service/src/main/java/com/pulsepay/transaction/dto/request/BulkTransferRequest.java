package com.pulsepay.transaction.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Data transfer object for initiating a bulk fund transfer from one source to multiple target accounts.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkTransferRequest {

    @NotNull(message = "Idempotency key is required")
    private UUID idempotencyKey;

    @NotNull(message = "Source account ID is required")
    private UUID sourceAccountId;

    @NotBlank(message = "Source account number is required")
    private String sourceAccountNumber;

    @NotEmpty(message = "At least one transfer item is required")
    private List<BulkTransferItem> items;

    /**
     * Nested DTO representing a single transfer item within a bulk transfer request.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BulkTransferItem {
        private UUID targetAccountId;
        private String targetAccountNumber;
        @NotNull
        private BigDecimal amount;
        private String description;
    }
}
