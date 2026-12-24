package com.pulsepay.user.config;

import com.pulsepay.user.constants.SecurityConstants;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Configuration providing the User Service BCrypt password encoder.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class PasswordEncoderConfig {

    /** Creates a BCryptPasswordEncoder bean with the User Service work factor. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(SecurityConstants.BCRYPT_STRENGTH);
    }
}
