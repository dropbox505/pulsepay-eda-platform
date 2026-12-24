package com.pulsepay.account.constants;

public final class OpenApiConstants {
    public static final String TITLE = "Account Service API";
    public static final String VERSION = "1.0.0";
    public static final String DESCRIPTION = """
            Core Account Service for the EDA PulsePay.

            Features:
            - Account opening with Saga pattern orchestration
            - OTP-based authentication with JWT
            - KYC and Fraud check integration
            - Outbox Pattern for guaranteed event delivery
            - CQRS with read/write separation
            - Redis caching for performance
            """;

    public static final String LICENSE_NAME = "Private - Internal Use Only";
    public static final String LICENSE_URL = "https://internal.banking.example.com";
    public static final String CONTACT_TEAM = "PulsePay Team";
    public static final String CONTACT_EMAIL = "banking-platform@example.com";
    public static final String EXTERNAL_DOCUMENTATION_DESCRIPTION =
            "EDA PulsePay Architecture Wiki";
    public static final String EXTERNAL_DOCUMENTATION_URL =
            "https://wiki.internal.banking.example.com/account-service";

    public static final String LOCAL_SERVER_URL = "http://localhost:8081";
    public static final String STAGING_SERVER_URL = "https://api-staging.banking.example.com";
    public static final String PRODUCTION_SERVER_URL = "https://api.banking.example.com";
    public static final String LOCAL_SERVER_DESCRIPTION = "Local Development";
    public static final String STAGING_SERVER_DESCRIPTION = "Staging";
    public static final String PRODUCTION_SERVER_DESCRIPTION = "Production";

    public static final String JWT_AUTH_DESCRIPTION = """
            JWT Bearer token authentication.

            Flow:
            1. Register customer via POST /api/v1/auth/register
            2. Send OTP via POST /api/v1/auth/send-otp
            3. Login via POST /api/v1/auth/login to receive JWT token
            4. Use the token as: Authorization: Bearer <token>
            """;

    private OpenApiConstants() {
    }
}
