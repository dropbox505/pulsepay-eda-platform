package com.pulsepay.user.constants;

public final class ApiMessages {
    public static final String DEFAULT_SUCCESS = "Success";
    public static final String REGISTRATION_SUCCESS =
            "Registration successful. Please verify your phone number with OTP.";
    public static final String OTP_SENT_SUCCESS = "OTP sent successfully";
    public static final String EMAIL_OTP_SENT_SUCCESS =
            "If the address can be verified, a code will be sent or remain available shortly.";
    public static final String EMAIL_ALREADY_VERIFIED = "Email address is already verified";
    public static final String EMAIL_VERIFICATION_SUCCESS = "Email address verified successfully";
    public static final String EMAIL_OTP_TEMPLATE_SUBJECT = "Verify your PulsePay email address";
    public static final String EMAIL_OTP_DELIVERY_FAILED = "Failed to send email verification OTP";
    public static final String PASSWORD_RESET_EMAIL_SUBJECT = "Reset your PulsePay password";
    public static final String EMAIL_TEMPORARILY_UNAVAILABLE =
            "Email service is temporarily unavailable. Please try again later.";
    public static final String FORGOT_PASSWORD_SUCCESS = "If that email exists, a reset link has been sent.";
    public static final String PASSWORD_RESET_SUCCESS =
            "Password reset successfully. Please login with your new password.";
    public static final String PASSWORD_CHANGED_SUCCESS = "Password changed successfully";
    public static final String LOGOUT_SUCCESS = "Logged out successfully";
    public static final String LOGOUT_ALL_SUCCESS = "Logged out from all devices successfully";

    public static final String INVALID_OTP = "Invalid OTP code. Please try again.";
    public static final String PHONE_ACCOUNT_NOT_FOUND =
            "No account found for this phone number. Please register first.";
    public static final String SUSPENDED_ACCOUNT =
            "Your account has been suspended. Please contact support.";
    public static final String INVALID_PHONE_OR_OTP = "Invalid phone number or OTP";
    public static final String INVALID_EMAIL_OR_PASSWORD = "Invalid email or password";
    public static final String ACCOUNT_NOT_VERIFIED =
            "Account not yet verified. Please verify your phone number.";
    public static final String ACCOUNT_NOT_ACTIVE = "Account is not active";

    public static final String EMAIL_ALREADY_REGISTERED = "Email already registered: %s";
    public static final String PHONE_ALREADY_REGISTERED = "Phone number already registered: %s";
    public static final String USER_NOT_FOUND_BY_ID = "User not found: %s";
    public static final String USER_NOT_FOUND_BY_EMAIL = "No account found for email: %s";
    public static final String USER_NOT_FOUND_BY_PHONE = "No account found for phone: %s";
    public static final String PASSWORDS_DO_NOT_MATCH = "New password and confirmation do not match";
    public static final String CURRENT_PASSWORD_INCORRECT = "Current password is incorrect";

    public static final String REFRESH_TOKEN_NOT_FOUND = "Refresh token not found";
    public static final String REFRESH_TOKEN_REVOKED = "Refresh token has been revoked";
    public static final String REFRESH_TOKEN_EXPIRED = "Refresh token has expired. Please login again.";
    public static final String PASSWORD_RESET_TOKEN_NOT_FOUND =
            "Password reset token not found or already used";
    public static final String PASSWORD_RESET_TOKEN_USED = "This reset token has already been used";
    public static final String PASSWORD_RESET_TOKEN_EXPIRED =
            "Reset token has expired. Please request a new one.";

    public static final String OTP_RATE_LIMIT = "Please wait %ds before requesting a new OTP";
    public static final String OTP_EXPIRED_OR_NOT_FOUND =
            "OTP has expired or was not found. Please request a new one.";
    public static final String OTP_NO_LONGER_VALID = "OTP is no longer valid.";
    public static final String OTP_TOO_MANY_ATTEMPTS = "Too many failed attempts. Please request a new OTP.";
    public static final String OTP_SERIALIZATION_FAILED = "OTP serialize failed";
    public static final String OTP_DESERIALIZATION_FAILED = "OTP deserialize failed";

    public static final String SMS_SENDER_NOT_CONFIGURED = "SMS sender is not configured";
    public static final String INVALID_PHONE_FORMAT = "Invalid phone number format";
    public static final String SMS_DELIVERY_FAILED = "Failed to send OTP SMS";
    public static final String SMS_TEMPORARILY_UNAVAILABLE = "SMS service temporarily unavailable";
    public static final String ACCESS_TOKEN_EXPIRED = "Access token has expired";
    public static final String INVALID_TOKEN = "Invalid token";
    public static final String AUTHENTICATION_REQUIRED = "Authentication required";
    public static final String ACCESS_DENIED = "Access denied";
    public static final String UNEXPECTED_ERROR = "An unexpected error occurred";
    public static final String WELCOME = "User Service is Running";
    public static final String SERVICE_STATUS_UP = "UP";
    public static final String DEFAULT_CUSTOMER_NAME = "Customer";
    public static final String KAFKA_PUBLISH_INTERRUPTED = "Interrupted while publishing user event %s to %s";
    public static final String KAFKA_PUBLISH_FAILED = "Failed to publish user event %s to %s";

    public static final String OTP_SMS_TEMPLATE =
            "Dear %s, %s is your OTP to verify your mobile number with PulsePay. Valid for %d minutes. "
                    + "Never share this OTP with anyone, including PulsePay representatives. - PulsePay";

    private ApiMessages() {
    }
}
