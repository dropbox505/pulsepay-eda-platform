package com.pulsepay.user.constants;

public final class UserApiPaths {
    public static final String BASE = "/api/v1/user";
    public static final String REGISTER = "/register";
    public static final String SEND_OTP = "/send-otp";
    public static final String VERIFY_OTP = "/verify-otp";
    public static final String SEND_EMAIL_OTP = "/email/send-otp";
    public static final String RESEND_EMAIL_OTP = "/email/resend-otp";
    public static final String VERIFY_EMAIL_OTP = "/email/verify-otp";
    public static final String EMAIL_VERIFICATION_STATUS = "/email/verification-status";
    public static final String LOGIN = "/login";
    public static final String REFRESH_TOKEN = "/refresh-token";
    public static final String FORGOT_PASSWORD = "/forgot-password";
    public static final String RESET_PASSWORD = "/reset-password";
    public static final String PROFILE = "/profile";
    public static final String CHANGE_PASSWORD = "/change-password";
    public static final String LOGOUT = "/logout";
    public static final String LOGOUT_ALL = "/logout-all";
    public static final String WELCOME = "/welcome";
    public static final String DLT = "/dlt";
    public static final String DLT_BY_ID = "/dlt/{id}";
    public static final String DLT_RETRY = "/dlt/{id}/retry";
    public static final String DLT_RESOLVE = "/dlt/{id}/resolve";

    public static final String ACTUATOR_HEALTH = "/actuator/health";
    public static final String ACTUATOR_INFO = "/actuator/info";
    public static final String OPENAPI_DOCS = "/v3/api-docs/**";
    public static final String SWAGGER_UI = "/swagger-ui/**";
    public static final String SWAGGER_UI_HTML = "/swagger-ui.html";
    public static final String ALL_PATHS = "/**";

    private UserApiPaths() {
    }
}
