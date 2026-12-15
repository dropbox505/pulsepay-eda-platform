package com.pulsepay.account.interfaces.dto;

import com.pulsepay.account.domain.model.AccountType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Data Transfer Object carrying the validated customer and account details required to open a new bank account.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record OpenAccountRequest(

    @NotBlank(message = "Customer ID is required")
    String customerId,

    @NotBlank(message = "First name is required")
    @Size(max = 100, message = "First name must not exceed 100 characters")
    String firstName,

    @NotBlank(message = "Last name is required")
    @Size(max = 100, message = "Last name must not exceed 100 characters")
    String lastName,

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid email address")
    String email,

    @Pattern(regexp = "^[+]?[0-9]{7,15}$", message = "Phone number must be valid (7-15 digits, optional + prefix)")
    String phone,

    @Past(message = "Date of birth must be in the past")
    LocalDate dateOfBirth,

    @NotBlank(message = "National ID is required")
    @Size(max = 50, message = "National ID must not exceed 50 characters")
    String nationalId,

    @Size(max = 500, message = "Address must not exceed 500 characters")
    String address,

    @NotNull(message = "Account type is required")
    AccountType accountType,

    @NotNull(message = "Initial deposit is required")
    @Positive(message = "Initial deposit must be positive")
    @DecimalMin(value = "100.00", message = "Minimum initial deposit is 100.00")
    BigDecimal initialDeposit,

    @Size(max = 3, message = "Currency must be a 3-character ISO currency code")
    String currency
) {
    /** Applies default currency of USD when none is provided in the request. */
    public OpenAccountRequest {
        if (currency == null || currency.isBlank()) {
            currency = "USD";
        }
    }
}
