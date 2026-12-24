package com.pulsepay.account.events;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.pulsepay.account.entity.AccountStatus;
import com.pulsepay.account.entity.AccountType;
import com.pulsepay.account.constants.KafkaEventConstants;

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
    private String eventType = KafkaEventConstants.ACCOUNT_OPENED;

    @Builder.Default
    private String version = "1.0";
}
