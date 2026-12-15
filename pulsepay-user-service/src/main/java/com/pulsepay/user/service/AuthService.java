package com.pulsepay.user.service;

import com.pulsepay.user.domain.entity.PasswordResetToken;
import com.pulsepay.user.domain.entity.RefreshToken;
import com.pulsepay.user.domain.entity.User;
import com.pulsepay.user.domain.enums.UserStatus;
import com.pulsepay.user.dto.request.*;
import com.pulsepay.user.dto.response.AuthResponse;
import com.pulsepay.user.dto.response.OtpSentResponse;
import com.pulsepay.user.event.PasswordResetEvent;
import com.pulsepay.user.event.UserLoginEvent;
import com.pulsepay.user.event.UserLogoutEvent;
import com.pulsepay.user.exception.InvalidCredentialsException;
import com.pulsepay.user.exception.InvalidTokenException;
import com.pulsepay.user.exception.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Service orchestrating authentication flows including OTP login, password login, token refresh, password reset, and logout.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final UserService userService;
    private final OtpService otpService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final PasswordResetService passwordResetService;
    private final KafkaNotificationService kafkaNotificationService;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redis;

    private static final String BLACKLIST_PREFIX = "token:blacklist:";

    @Value("${app.password-reset.base-url:http://localhost:3000}")
    private String passwordResetBaseUrl;

    @Value("${jwt.access-token.expiration}")
    private long accessTokenExpiration;

    /** Sends an OTP to the phone number in the request and returns dispatch confirmation details. */
    public OtpSentResponse sendOtp(SendOtpRequest req) {
        otpService.sendOtp(req.phoneNumber());
        log.info("OTP sent to {}", req.phoneNumber());
        return OtpSentResponse.builder()
                .phoneNumber(req.phoneNumber())
                .message("OTP sent successfully")
                .expiresIn(300)
                .build();
    }

    /** Verifies the OTP code, activates the user's phone, and issues JWT tokens upon successful verification. */
    public AuthResponse verifyOtpAndLogin(VerifyOtpRequest req) {
        boolean verified = otpService.verifyOtp(req.phoneNumber(), req.otpCode());
        if (!verified) {
            throw new InvalidCredentialsException("Invalid OTP code. Please try again.");
        }

        User user;
        try {
            user = userService.findByPhoneNumber(req.phoneNumber());
        } catch (UserNotFoundException ex) {
            throw new InvalidCredentialsException("No account found for this phone number. Please register first.");
        }

        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw new InvalidCredentialsException("Your account has been suspended. Please contact support.");
        }

        if (!user.isPhoneVerified()) {
            user.setPhoneVerified(true);
            user.setStatus(UserStatus.ACTIVE);
        }

        otpService.invalidate(req.phoneNumber());

        user.setLastLoginAt(Instant.now());

        String accessToken = jwtService.generateAccessToken(user);
        RefreshToken refreshToken = refreshTokenService.create(user);

        publishLoginEvent(user, "OTP");

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.getToken())
                .expiresIn(accessTokenExpiration / 1000)
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .roles(List.of("ROLE_CUSTOMER"))
                .build();
    }

    /** Authenticates the user with email and password and issues JWT tokens on success. */
    public AuthResponse login(LoginRequest req) {
        User user;
        try {
            user = userService.findByEmail(req.email());
        } catch (UserNotFoundException ex) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        if (user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            throw new InvalidCredentialsException("Account not yet verified. Please verify your phone number.");
        }
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw new InvalidCredentialsException("Your account has been suspended. Please contact support.");
        }

        user.setLastLoginAt(Instant.now());

        String accessToken = jwtService.generateAccessToken(user);
        RefreshToken refreshToken = refreshTokenService.create(user);

        publishLoginEvent(user, "PASSWORD");

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.getToken())
                .expiresIn(accessTokenExpiration / 1000)
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .roles(List.of("ROLE_CUSTOMER"))
                .build();
    }

    /** Validates the refresh token, rotates it, and issues a new access token. */
    public AuthResponse refreshToken(RefreshTokenRequest req) {
        RefreshToken rt = refreshTokenService.findAndValidate(req.refreshToken());
        User user = rt.getUser();

        // Revoke the old token before issuing a new one — prevents an attacker
        // who stole the old refresh token from continuing to use it after rotation.
        refreshTokenService.revokeByToken(rt.getToken());

        String newAccessToken = jwtService.generateAccessToken(user);
        RefreshToken newRefreshToken = refreshTokenService.create(user);

        return AuthResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken.getToken())
                .expiresIn(accessTokenExpiration / 1000)
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .roles(List.of("ROLE_CUSTOMER"))
                .build();
    }

    /** Creates a password reset token and publishes a password-reset event with the reset URL. */
    public void forgotPassword(ForgotPasswordRequest req) {
        User user;
        try {
            user = userService.findByEmail(req.email());
        } catch (UserNotFoundException ex) {
            log.warn("Forgot password requested for unknown email: {}", req.email());
            return;
        }

        PasswordResetToken token = passwordResetService.createToken(user);

        // Build the full reset URL here so the raw token value never travels on
        // the Kafka bus. The notification service embeds the URL in the email directly.
        String resetUrl = passwordResetBaseUrl + "/reset-password?token=" + token.getToken();

        kafkaNotificationService.publishPasswordReset(PasswordResetEvent.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .resetUrl(resetUrl)
                .requestedAt(Instant.now())
                .build());

        log.info("Password reset requested for userId={}", user.getId());
    }

    /** Validates the reset token, updates the user's password, and revokes all refresh tokens. */
    public void resetPassword(ResetPasswordRequest req) {
        PasswordResetToken token = passwordResetService.findAndValidate(req.resetToken());
        User user = token.getUser();

        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));

        passwordResetService.markUsed(token);
        refreshTokenService.revokeAllByUser(user);

        log.info("Password reset completed for userId={}", user.getId());
    }

    /** Blacklists the current access token JTI, revokes the refresh token, and publishes a logout event. */
    public void logout(LogoutRequest req, String jti, String email) {
        if (jti != null && !jti.isBlank()) {
            long ttlSeconds = accessTokenExpiration / 1000;
            redis.opsForValue().set(BLACKLIST_PREFIX + jti, "1", Duration.ofSeconds(ttlSeconds + 60));
        }
        if (req != null && req.refreshToken() != null) {
            refreshTokenService.revokeByToken(req.refreshToken());
        }
        if (email != null) {
            try {
                User user = userService.findByEmail(email);
                kafkaNotificationService.publishUserLogout(UserLogoutEvent.builder()
                        .userId(user.getId())
                        .email(user.getEmail())
                        .logoutMethod(UserLogoutEvent.METHOD_SINGLE)
                        .logoutAt(Instant.now())
                        .build());
            } catch (Exception ex) {
                log.warn("Could not publish logout event for {}: {}", email, ex.getMessage());
            }
        }
    }

    /** Revokes all refresh tokens for the user, blacklists the current access token, and publishes an all-devices logout event. */
    public void logoutAll(String email, String jti) {
        User user = userService.findByEmail(email);

        if (jti != null && !jti.isBlank()) {
            long ttlSeconds = accessTokenExpiration / 1000;
            redis.opsForValue().set(BLACKLIST_PREFIX + jti, "1", Duration.ofSeconds(ttlSeconds + 60));
        }

        refreshTokenService.revokeAllByUser(user);

        kafkaNotificationService.publishUserLogout(UserLogoutEvent.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .logoutMethod(UserLogoutEvent.METHOD_ALL_DEVICES)
                .logoutAt(Instant.now())
                .build());

        log.info("All sessions revoked for userId={}", user.getId());
    }

    /** Returns true if the given JWT ID has been added to the Redis blacklist. */
    public boolean isTokenBlacklisted(String jti) {
        return Boolean.TRUE.equals(redis.hasKey(BLACKLIST_PREFIX + jti));
    }

    /** Builds and publishes a UserLoginEvent for the given user and login method. */
    private void publishLoginEvent(User user, String method) {
        kafkaNotificationService.publishUserLogin(UserLoginEvent.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .loginMethod(method)
                .loginAt(Instant.now())
                .build());
    }
}
