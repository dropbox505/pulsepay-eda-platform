package com.pulsepay.account.constants;

public final class ValidationConstants {
    public static final int NAME_MAX_LENGTH = 100;
    public static final int NATIONAL_ID_MAX_LENGTH = 50;
    public static final int ADDRESS_MAX_LENGTH = 500;
    public static final int CURRENCY_LENGTH = 3;

    public static final String PHONE_PATTERN = "^[+]?[0-9]{7,15}$";
    public static final String MIN_INITIAL_DEPOSIT = "100.00";

    public static final String CUSTOMER_ID_REQUIRED = "Customer ID is required";
    public static final String FIRST_NAME_REQUIRED = "First name is required";
    public static final String FIRST_NAME_MAX_LENGTH = "First name must not exceed 100 characters";
    public static final String LAST_NAME_REQUIRED = "Last name is required";
    public static final String LAST_NAME_MAX_LENGTH = "Last name must not exceed 100 characters";
    public static final String EMAIL_REQUIRED = "Email is required";
    public static final String INVALID_EMAIL = "Email must be a valid email address";
    public static final String INVALID_PHONE = "Phone number must be valid (7-15 digits, optional + prefix)";
    public static final String DATE_OF_BIRTH_PAST = "Date of birth must be in the past";
    public static final String NATIONAL_ID_REQUIRED = "National ID is required";
    public static final String NATIONAL_ID_MAX_LENGTH_MESSAGE = "National ID must not exceed 50 characters";
    public static final String ADDRESS_MAX_LENGTH_MESSAGE = "Address must not exceed 500 characters";
    public static final String ACCOUNT_TYPE_REQUIRED = "Account type is required";
    public static final String INITIAL_DEPOSIT_REQUIRED = "Initial deposit is required";
    public static final String INITIAL_DEPOSIT_POSITIVE = "Initial deposit must be positive";
    public static final String INITIAL_DEPOSIT_MINIMUM = "Minimum initial deposit is 100.00";
    public static final String CURRENCY_LENGTH_MESSAGE =
            "Currency must be a 3-character ISO currency code";

    private ValidationConstants() {
    }
}
