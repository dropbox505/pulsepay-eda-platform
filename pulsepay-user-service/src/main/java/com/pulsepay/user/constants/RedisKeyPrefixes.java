package com.pulsepay.user.constants;

public final class RedisKeyPrefixes {
    public static final String TOKEN_BLACKLIST = "token:blacklist:";
    public static final String OTP_SESSION = "otp:session:";
    public static final String EMAIL_OTP_SESSION = "otp:email:session:";
    public static final String OTP_RATE_LIMIT = "otp:rate-limit:";
    public static final String OTP_ATTEMPT_COUNT = "otp:attempts:";
    public static final String PASSWORD_RESET_RATE_LIMIT = "password-reset:rate-limit:";
    public static final String TOKEN_BLACKLISTED_VALUE = "1";

    private RedisKeyPrefixes() {
    }
}
