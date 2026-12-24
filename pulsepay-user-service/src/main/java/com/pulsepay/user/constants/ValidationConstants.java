package com.pulsepay.user.constants;

public final class ValidationConstants {
    public static final int NAME_MIN_LENGTH = 2;
    public static final int NAME_MAX_LENGTH = 100;
    public static final int PASSWORD_MIN_LENGTH = 8;
    public static final int PASSWORD_MAX_LENGTH = 128;
    public static final int OTP_MIN_LENGTH = 4;
    public static final int OTP_MAX_LENGTH = 8;

    public static final String INDIAN_PHONE_NUMBER_PATTERN = "^\\+91[6-9]\\d{9}$";
    public static final String PASSWORD_PATTERN = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&]).+$";
    public static final String OTP_DIGITS_PATTERN = "^\\d+$";

    public static final String EXAMPLE_EMAIL = "john.doe@example.com";
    public static final String EXAMPLE_PHONE_NUMBER = "+919876543210";
    public static final String EXAMPLE_OTP = "123456";

    public static final String FIRST_NAME_REQUIRED = "First name is required";
    public static final String FIRST_NAME_LENGTH =
            "First name must be " + NAME_MIN_LENGTH + "-" + NAME_MAX_LENGTH + " characters";
    public static final String LAST_NAME_REQUIRED = "Last name is required";
    public static final String LAST_NAME_LENGTH =
            "Last name must be " + NAME_MIN_LENGTH + "-" + NAME_MAX_LENGTH + " characters";
    public static final String EMAIL_REQUIRED = "Email is required";
    public static final String INVALID_EMAIL = "Invalid email format";
    public static final String PHONE_NUMBER_REQUIRED = "Phone number is required";
    public static final String INVALID_PHONE_NUMBER =
            "Phone must be a valid Indian mobile number (e.g. " + EXAMPLE_PHONE_NUMBER + ")";
    public static final String PASSWORD_REQUIRED = "Password is required";
    public static final String PASSWORD_LENGTH =
            "Password must be " + PASSWORD_MIN_LENGTH + "-" + PASSWORD_MAX_LENGTH + " characters";
    public static final String PASSWORD_COMPLEXITY =
            "Password must contain uppercase, lowercase, digit, and special character";
    public static final String CURRENT_PASSWORD_REQUIRED = "Current password is required";
    public static final String NEW_PASSWORD_REQUIRED = "New password is required";
    public static final String CONFIRM_PASSWORD_REQUIRED = "Confirm password is required";
    public static final String RESET_TOKEN_REQUIRED = "Reset token is required";
    public static final String REFRESH_TOKEN_REQUIRED = "Refresh token is required";
    public static final String OTP_REQUIRED = "OTP code is required";
    public static final String OTP_DIGITS_ONLY = "OTP must contain only digits";

    private ValidationConstants() {
    }
}
