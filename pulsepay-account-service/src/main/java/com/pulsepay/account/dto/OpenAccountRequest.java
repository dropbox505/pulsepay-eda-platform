package com.pulsepay.account.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.pulsepay.account.entity.AccountType;
import com.pulsepay.account.constants.AccountConstants;
import com.pulsepay.account.constants.ValidationConstants;

/**
 * Data Transfer Object carrying the validated customer and account details required to open a new bank account.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public record OpenAccountRequest(

    @NotBlank(message = ValidationConstants.CUSTOMER_ID_REQUIRED)
    String customerId,

    @NotBlank(message = ValidationConstants.FIRST_NAME_REQUIRED)
    @Size(max = ValidationConstants.NAME_MAX_LENGTH, message = ValidationConstants.FIRST_NAME_MAX_LENGTH)
    String firstName,

    @NotBlank(message = ValidationConstants.LAST_NAME_REQUIRED)
    @Size(max = ValidationConstants.NAME_MAX_LENGTH, message = ValidationConstants.LAST_NAME_MAX_LENGTH)
    String lastName,

    @NotBlank(message = ValidationConstants.EMAIL_REQUIRED)
    @Email(message = ValidationConstants.INVALID_EMAIL)
    String email,

    @Pattern(regexp = ValidationConstants.PHONE_PATTERN, message = ValidationConstants.INVALID_PHONE)
    String phone,

    @Past(message = ValidationConstants.DATE_OF_BIRTH_PAST)
    LocalDate dateOfBirth,

    @NotBlank(message = ValidationConstants.NATIONAL_ID_REQUIRED)
    @Size(max = ValidationConstants.NATIONAL_ID_MAX_LENGTH,
            message = ValidationConstants.NATIONAL_ID_MAX_LENGTH_MESSAGE)
    String nationalId,

    @Size(max = ValidationConstants.ADDRESS_MAX_LENGTH,
            message = ValidationConstants.ADDRESS_MAX_LENGTH_MESSAGE)
    String address,

    @NotNull(message = ValidationConstants.ACCOUNT_TYPE_REQUIRED)
    AccountType accountType,

    @NotNull(message = ValidationConstants.INITIAL_DEPOSIT_REQUIRED)
    @Positive(message = ValidationConstants.INITIAL_DEPOSIT_POSITIVE)
    @DecimalMin(value = ValidationConstants.MIN_INITIAL_DEPOSIT,
            message = ValidationConstants.INITIAL_DEPOSIT_MINIMUM)
    BigDecimal initialDeposit,

    @Size(max = ValidationConstants.CURRENCY_LENGTH,
            message = ValidationConstants.CURRENCY_LENGTH_MESSAGE)
    String currency
) {
    /** Applies default currency of USD when none is provided in the request. */
    public OpenAccountRequest {
        if (currency == null || currency.isBlank()) {
            currency = AccountConstants.DEFAULT_CURRENCY;
        }
    }
}
