package com.pulsepay.transaction.pdf;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;

/**
 * Immutable data holder passed to the Thymeleaf receipt template, with pre-formatted values for all display fields.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Getter
@Builder
public class ReceiptContext {

    private final TxnData      transaction;
    private final CustomerData customer;
    private final AccountData  account;
    private final AuditData    audit;
    private final String       documentHash;
    private final String       generatedAt;
    private final String       bankName;
    private final String       bankTagline;

    // ── Nested records ──────────────────────────────────────────────────────

    /**
     * Nested data class holding pre-formatted transaction fields for the PDF receipt template.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    @Getter
    @Builder
    public static class TxnData {
        // IDs
        private final String id;
        private final String referenceNumber;
        private final String correlationId;

        // Amount
        private final BigDecimal amount;
        private final String     amountFormatted;    // "₹ 25,000.00"
        private final String     feeFormatted;       // "₹ 0.00"
        private final String     totalFormatted;     // "₹ 25,000.00"
        private final String     currency;
        private final String     exchangeRate;

        // Type & Status
        private final String type;                   // "TRANSFER"
        private final String typeLabel;              // "⇄ TRANSFER"
        private final String typeClass;              // "type-transfer"
        private final String status;                 // "COMPLETED"
        private final String statusClass;            // "status-completed"

        // Accounts
        private final String sourceAccountNumber;
        private final String targetAccountNumber;    // may be "N/A"

        // Channel
        private final String channel;               // "WEB"
        private final String channelLabel;          // "🌐 WEB BANKING"

        // Timestamps (pre-formatted)
        private final String initiatedAt;           // "09 Dec 2026, 09:14:02 IST"
        private final String completedAt;           // "09 Dec 2026, 09:14:03 IST" or "Pending"
        private final boolean isCompleted;

        // Other
        private final String description;
        private final String failureReason;
        private final String riskScore;
    }

    /**
     * Nested data class holding customer identification and contact details for the receipt.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    @Getter
    @Builder
    public static class CustomerData {
        private final String customerId;
        private final String name;
        private final String email;
        private final String phone;
    }

    /**
     * Nested data class holding account metadata such as type, branch, and IFSC code for the receipt.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    @Getter
    @Builder
    public static class AccountData {
        private final String accountNumber;
        private final String accountType;
        private final String branchCode;
        private final String ifscCode;
    }

    /**
     * Nested data class holding audit trail information including IP address, device, and authentication mode.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    @Getter
    @Builder
    public static class AuditData {
        private final String createdBy;
        private final String ipAddress;
        private final String deviceInfo;
        private final String sessionId;
        private final String authMode;
    }
}
