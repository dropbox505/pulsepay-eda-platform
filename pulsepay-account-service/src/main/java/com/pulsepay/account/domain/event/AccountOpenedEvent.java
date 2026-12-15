package com.pulsepay.account.domain.event;

import com.pulsepay.account.domain.model.AccountStatus;
import com.pulsepay.account.domain.model.AccountType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Domain event published via the Outbox Pattern when a new bank account is successfully created.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountOpenedEvent {

    private String eventId;
    private String accountId;
    private String accountNumber;
    private String customerId;
    private String customerEmail;
    private String customerPhone;
    private String firstName;
    private String lastName;
    private AccountType accountType;
    private AccountStatus accountStatus;
    private BigDecimal balance;
    private String currency;
    private LocalDateTime occurredAt;

    @Builder.Default
    private String eventType = "ACCOUNT_OPENED";

    @Builder.Default
    private String version = "1.0";
}
