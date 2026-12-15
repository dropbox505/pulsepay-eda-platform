package com.pulsepay.transaction.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Data transfer object carrying the amount and metadata required to perform a debit or credit balance update.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BalanceUpdateRequest {

    private BigDecimal amount;
    private String currency;
    private String transactionReference;
    private String description;
}
