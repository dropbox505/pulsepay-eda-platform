package com.pulsepay.transaction.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Data transfer object representing basic account information returned by the Account Service client.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountInfo {

    private UUID id;
    private String accountNumber;
    private String status;
    private BigDecimal availableBalance;
    private String currency;
}
