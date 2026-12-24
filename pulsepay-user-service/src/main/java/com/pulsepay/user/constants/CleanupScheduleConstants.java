package com.pulsepay.user.constants;

public final class CleanupScheduleConstants {
    public static final String REFRESH_TOKEN_CLEANUP_CRON = "0 0 3 * * *";
    public static final String PASSWORD_RESET_CLEANUP_CRON = "0 0 4 * * *";

    private CleanupScheduleConstants() {
    }
}
