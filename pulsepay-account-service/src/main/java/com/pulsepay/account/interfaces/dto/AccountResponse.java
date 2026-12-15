package com.pulsepay.account.interfaces.dto;

import com.pulsepay.account.domain.model.AccountStatus;
import com.pulsepay.account.domain.model.AccountType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Data Transfer Object carrying account details returned to API callers after account operations.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record AccountResponse(
    String accountId,
    String accountNumber,
    String customerId,
    String customerName,
    String customerEmail,
    AccountType accountType,
    AccountStatus accountStatus,
    BigDecimal balance,
    String currency,
    BigDecimal interestRate,
    BigDecimal overdraftLimit,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
