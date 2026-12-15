package com.pulsepay.transaction.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Account Service response model used to enrich transaction receipts with customer and account details.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountDetailResponse {

    private UUID        id;
    private String      accountNumber;
    private String      accountType;      // SAVINGS / CHECKING / CURRENT
    private String      status;
    private BigDecimal  balance;
    private String      currency;
    private String      branchCode;
    private String      ifscCode;
    private CustomerDetail customer;

    /**
     * Nested DTO holding customer personal details associated with an account.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomerDetail {
        private String customerId;
        private String firstName;
        private String lastName;
        private String email;
        private String phone;
    }
}
