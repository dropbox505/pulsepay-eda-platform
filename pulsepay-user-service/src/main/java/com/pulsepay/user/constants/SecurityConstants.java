package com.pulsepay.user.constants;

public final class SecurityConstants {
    public static final int BCRYPT_STRENGTH = 12;
    public static final long MAX_ACCESS_TOKEN_LIFETIME_MILLIS = 900_000L;
    public static final String BEARER_PREFIX = "Bearer ";
    public static final String JWT_EMAIL_CLAIM = "email";
    public static final String JWT_TYPE_CLAIM = "type";
    public static final String JWT_ROLES_CLAIM = "roles";
    public static final String ACCESS_TOKEN_TYPE = "ACCESS";
    public static final String CUSTOMER_ROLE = "ROLE_CUSTOMER";
    public static final String USER_ROLE = "ROLE_USER";
    public static final String ADMIN_ROLE = "ROLE_ADMIN";
    public static final String OPENAPI_BEARER_SCHEME = "bearerAuth";
    public static final String OPENAPI_BEARER_SCHEME_TYPE = "bearer";
    public static final String JWT_TOKEN_FORMAT = "JWT";

    private SecurityConstants() {
    }
}
