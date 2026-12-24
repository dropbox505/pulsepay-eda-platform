package com.pulsepay.user.config;

import com.twilio.Twilio;
import com.pulsepay.user.constants.TwilioConstants;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * Twilio SDK configuration that initialises the Twilio client with account credentials or enables mock mode.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Configuration
public class TwilioConfig {

    @Value("${twilio.account-sid}")
    private String accountSid;

    @Value("${twilio.auth-token}")
    private String authToken;

    @Getter
    @Value("${twilio.mock-enabled}")
    private boolean mockEnabled;

    /** Initialises the Twilio SDK on startup, or logs a mock-mode notice if mocking is enabled. */
    @PostConstruct
    public void init() {
        if (!mockEnabled) {
            Twilio.init(accountSid, authToken);
            log.info("Twilio SDK initialized for account {}***",
                    accountSid.substring(0, Math.min(accountSid.length(), TwilioConstants.ACCOUNT_SID_LOG_PREFIX_LENGTH)));
        } else {
            log.info("Twilio running in MOCK mode");
        }
    }
}
