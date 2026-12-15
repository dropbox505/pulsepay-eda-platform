package com.pulsepay.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Configuration providing a BCrypt password encoder bean with strength 12 for the User Service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class PasswordEncoderConfig {

    /** Creates a BCryptPasswordEncoder bean with work factor 12. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
