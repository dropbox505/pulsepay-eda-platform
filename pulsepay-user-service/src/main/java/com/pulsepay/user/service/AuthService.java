package com.pulsepay.user.service;

import com.pulsepay.user.dto.request.*;
import com.pulsepay.user.dto.response.AuthResponse;
import com.pulsepay.user.dto.response.OtpSentResponse;
import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.constants.AuthEventConstants;
import com.pulsepay.user.constants.RedisKeyPrefixes;
import com.pulsepay.user.constants.SecurityConstants;
import com.pulsepay.user.entity.PasswordResetToken;
import com.pulsepay.user.entity.RefreshToken;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.enums.LoginFailureReason;
import com.pulsepay.user.enums.LoginMethod;
import com.pulsepay.user.enums.UserStatus;
import com.pulsepay.user.event.UserEventMetadata;
import com.pulsepay.user.event.UserLoginFailedEvent;
import com.pulsepay.user.event.UserLoginSuccessEvent;
import com.pulsepay.user.event.UserLogoutEvent;
import com.pulsepay.user.event.UserPasswordResetRequestedEvent;
import com.pulsepay.user.event.UserSuspiciousActivityEvent;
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
import java.util.Optional;
import java.util.concurrent.TimeUnit;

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
    private final PasswordResetEmailDeliveryService passwordResetEmailDeliveryService;
    private final KafkaNotificationService kafkaNotificationService;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redis;

    @Value("${otp.ttl-seconds}")
    private long otpTtlSeconds;

    @Value("${password-reset.token-expiry-minutes}")
    private long passwordResetTokenExpiryMinutes;

    @Value("${password-reset.rate-limit-seconds:60}")
    private long passwordResetRateLimitSeconds;

    @Value("${jwt.blacklist-grace-seconds}")
    private long blacklistGraceSeconds;

    /** Sends an OTP to the phone number in the request and returns dispatch confirmation details. */
    public OtpSentResponse sendOtp(SendOtpRequest req) {
        otpService.sendOtp(req.phoneNumber());
        log.info("OTP sent");
        return OtpSentResponse.builder()
                .phoneNumber(req.phoneNumber())
                .message(ApiMessages.OTP_SENT_SUCCESS)
                .expiresIn(Math.toIntExact(otpTtlSeconds))
                .build();
    }

    /** Sends an OTP to a registered email address. */
    public void sendEmailOtp(SendEmailOtpRequest req) {
        otpService.sendEmailOtp(req.email());
    }

    /** Resends an email OTP subject to the same configured cooldown. */
    public void resendEmailOtp(SendEmailOtpRequest req) {
        otpService.resendEmailOtp(req.email());
    }

    /** Verifies an email OTP without changing the independent phone verification state. */
    public boolean verifyEmailOtp(VerifyEmailOtpRequest req) {
        return otpService.verifyEmailOtp(req.email(), req.otpCode());
    }

    /** Verifies the OTP code, activates the user's phone, and issues JWT tokens upon successful verification. */
    public AuthResponse verifyOtpAndLogin(VerifyOtpRequest req) {
        boolean verified = otpService.verifyOtp(req.phoneNumber(), req.otpCode());
        if (!verified) {
            publishUserLoginFailed(null, req.phoneNumber(), LoginFailureReason.INVALID_OTP, LoginMethod.OTP);
            throw new InvalidCredentialsException(ApiMessages.INVALID_OTP);
        }

        User user;
        try {
            user = userService.findByPhoneNumber(req.phoneNumber());
        } catch (UserNotFoundException ex) {
            publishUserLoginFailed(null, req.phoneNumber(),
                    LoginFailureReason.ACCOUNT_NOT_FOUND, LoginMethod.OTP);
            throw new InvalidCredentialsException(ApiMessages.PHONE_ACCOUNT_NOT_FOUND);
        }

        if (user.getStatus() == UserStatus.SUSPENDED) {
            publishUserSuspiciousActivity(user, AuthEventConstants.SUSPENDED_ACCOUNT_LOGIN_ATTEMPT, LoginMethod.OTP);
            throw new InvalidCredentialsException(ApiMessages.SUSPENDED_ACCOUNT);
        }
        if (user.getStatus() == UserStatus.DELETED) {
            publishUserLoginFailed(user, user.getEmail(), LoginFailureReason.ACCOUNT_DELETED, LoginMethod.OTP);
            throw new InvalidCredentialsException(ApiMessages.INVALID_PHONE_OR_OTP);
        }

        if (!user.isPhoneVerified()) {
            user.setPhoneVerified(Boolean.TRUE);
            user.setStatus(UserStatus.ACTIVE);
        }

        otpService.invalidate(req.phoneNumber());

        user.setLastLoginAt(Instant.now());

        String accessToken = jwtService.generateAccessToken(user);
        RefreshToken refreshToken = refreshTokenService.create(user);

        publishLoginEvent(user, LoginMethod.OTP);

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.getToken())
                .expiresIn(TimeUnit.MILLISECONDS.toSeconds(jwtService.getAccessTokenExpiration()))
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .roles(List.of(SecurityConstants.CUSTOMER_ROLE))
                .build();
    }

    /** Authenticates the user with email and password and issues JWT tokens on success. */
    public AuthResponse login(LoginRequest req) {
        User user;
        try {
            user = userService.findByEmail(req.email());
        } catch (UserNotFoundException ex) {
            publishUserLoginFailed(null, req.email(),
                    LoginFailureReason.ACCOUNT_NOT_FOUND, LoginMethod.PASSWORD);
            throw new InvalidCredentialsException(ApiMessages.INVALID_EMAIL_OR_PASSWORD);
        }

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            publishUserLoginFailed(user, user.getEmail(),
                    LoginFailureReason.INVALID_PASSWORD, LoginMethod.PASSWORD);
            throw new InvalidCredentialsException(ApiMessages.INVALID_EMAIL_OR_PASSWORD);
        }

        if (user.getStatus() == UserStatus.DELETED) {
            publishUserLoginFailed(user, user.getEmail(),
                    LoginFailureReason.ACCOUNT_DELETED, LoginMethod.PASSWORD);
            throw new InvalidCredentialsException(ApiMessages.INVALID_EMAIL_OR_PASSWORD);
        }
        if (user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            publishUserLoginFailed(user, user.getEmail(),
                    LoginFailureReason.ACCOUNT_PENDING_VERIFICATION, LoginMethod.PASSWORD);
            throw new InvalidCredentialsException(ApiMessages.ACCOUNT_NOT_VERIFIED);
        }
        if (user.getStatus() == UserStatus.SUSPENDED) {
            publishUserSuspiciousActivity(user,
                    AuthEventConstants.SUSPENDED_ACCOUNT_LOGIN_ATTEMPT, LoginMethod.PASSWORD);
            throw new InvalidCredentialsException(ApiMessages.SUSPENDED_ACCOUNT);
        }

        user.setLastLoginAt(Instant.now());

        String accessToken = jwtService.generateAccessToken(user);
        RefreshToken refreshToken = refreshTokenService.create(user);

        publishLoginEvent(user, LoginMethod.PASSWORD);

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.getToken())
                .expiresIn(TimeUnit.MILLISECONDS.toSeconds(jwtService.getAccessTokenExpiration()))
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .roles(List.of(SecurityConstants.CUSTOMER_ROLE))
                .build();
    }

    /** Validates the refresh token, rotates it, and issues a new access token. */
    public AuthResponse refreshToken(RefreshTokenRequest req) {
        RefreshToken rt = refreshTokenService.findAndValidate(req.refreshToken());
        User user = rt.getUser();
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidTokenException(ApiMessages.ACCOUNT_NOT_ACTIVE);
        }

        // Revoke the old token before issuing a new one — prevents an attacker
        // who stole the old refresh token from continuing to use it after rotation.
        refreshTokenService.revokeByToken(rt.getToken());

        String newAccessToken = jwtService.generateAccessToken(user);
        RefreshToken newRefreshToken = refreshTokenService.create(user);

        return AuthResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken.getToken())
                .expiresIn(TimeUnit.MILLISECONDS.toSeconds(jwtService.getAccessTokenExpiration()))
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .roles(List.of(SecurityConstants.CUSTOMER_ROLE))
                .build();
    }

    /** Creates a one-time reset token, sends its link, and publishes reset-request metadata. */
    public void forgotPassword(ForgotPasswordRequest req) {
        User user;
        try {
            user = userService.findByEmail(req.email());
        } catch (UserNotFoundException ex) {
            return;
        }

        Boolean allowed = redis.opsForValue().setIfAbsent(
                RedisKeyPrefixes.PASSWORD_RESET_RATE_LIMIT + user.getId(),
                RedisKeyPrefixes.TOKEN_BLACKLISTED_VALUE,
                Duration.ofSeconds(passwordResetRateLimitSeconds));
        if (allowed == null) {
            throw new IllegalStateException("Could not establish password-reset request limit");
        }
        if (!allowed) {
            return;
        }

        String resetToken = passwordResetService.createToken(user);
        passwordResetEmailDeliveryService.sendResetLink(
                user.getEmail(), user.getFullName(), resetToken, Math.toIntExact(passwordResetTokenExpiryMinutes));

        UserEventMetadata metadata = UserEventMetadata.create(UserPasswordResetRequestedEvent.EVENT_TYPE);
        kafkaNotificationService.publishPasswordReset(UserPasswordResetRequestedEvent.builder()
                .eventId(metadata.eventId())
                .eventType(metadata.eventType())
                .eventVersion(metadata.eventVersion())
                .correlationId(metadata.correlationId())
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .occurredAt(metadata.occurredAt())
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
    public void logout(LogoutRequest req, String jti, String userId) {
        if (jti != null && !jti.isBlank()) {
            long ttlSeconds = TimeUnit.MILLISECONDS.toSeconds(jwtService.getAccessTokenExpiration());
            redis.opsForValue().set(RedisKeyPrefixes.TOKEN_BLACKLIST + jti,
                    RedisKeyPrefixes.TOKEN_BLACKLISTED_VALUE,
                    Duration.ofSeconds(ttlSeconds + blacklistGraceSeconds));
        }
        if (req != null && req.refreshToken() != null) {
            refreshTokenService.revokeByToken(req.refreshToken());
        }
        if (userId != null) {
            Optional<User> userResult = userService.findOptionalById(userId);
            if (userResult.isEmpty()) {
                log.warn("Could not publish logout event; user was not found for userId={}", userId);
                return;
            }
            User user = userResult.orElseThrow();
            UserEventMetadata metadata = UserEventMetadata.create(UserLogoutEvent.EVENT_TYPE);
            kafkaNotificationService.publishUserLogout(UserLogoutEvent.builder()
                    .eventId(metadata.eventId())
                    .eventType(metadata.eventType())
                    .eventVersion(metadata.eventVersion())
                    .correlationId(metadata.correlationId())
                    .userId(user.getId())
                    .email(user.getEmail())
                    .logoutMethod(UserLogoutEvent.METHOD_SINGLE)
                    .occurredAt(metadata.occurredAt())
                    .build());
        }
    }

    /** Revokes all refresh tokens for the user, blacklists the current access token, and publishes an all-devices logout event. */
    public void logoutAll(String userId, String jti) {
        User user = userService.findById(userId);

        if (jti != null && !jti.isBlank()) {
            long ttlSeconds = TimeUnit.MILLISECONDS.toSeconds(jwtService.getAccessTokenExpiration());
            redis.opsForValue().set(RedisKeyPrefixes.TOKEN_BLACKLIST + jti,
                    RedisKeyPrefixes.TOKEN_BLACKLISTED_VALUE,
                    Duration.ofSeconds(ttlSeconds + blacklistGraceSeconds));
        }

        refreshTokenService.revokeAllByUser(user);

        UserEventMetadata metadata = UserEventMetadata.create(UserLogoutEvent.EVENT_TYPE);
        kafkaNotificationService.publishUserLogout(UserLogoutEvent.builder()
                .eventId(metadata.eventId())
                .eventType(metadata.eventType())
                .eventVersion(metadata.eventVersion())
                .correlationId(metadata.correlationId())
                .userId(user.getId())
                .email(user.getEmail())
                .logoutMethod(UserLogoutEvent.METHOD_ALL_DEVICES)
                .occurredAt(metadata.occurredAt())
                .build());

        log.info("All sessions revoked for userId={}", user.getId());
    }

    /** Returns true if the given JWT ID has been added to the Redis blacklist. */
    public boolean isTokenBlacklisted(String jti) {
        return Boolean.TRUE.equals(redis.hasKey(RedisKeyPrefixes.TOKEN_BLACKLIST + jti));
    }

    /** Builds and publishes the successful-login event for the given user and login method. */
    private void publishLoginEvent(User user, LoginMethod method) {
        UserEventMetadata metadata = UserEventMetadata.create(UserLoginSuccessEvent.EVENT_TYPE);
        kafkaNotificationService.publishUserLoginSuccess(UserLoginSuccessEvent.builder()
                .eventId(metadata.eventId())
                .eventType(metadata.eventType())
                .eventVersion(metadata.eventVersion())
                .correlationId(metadata.correlationId())
                .userId(user.getId())
                .email(user.getEmail())
                .loginMethod(method.name())
                .occurredAt(metadata.occurredAt())
                .build());
    }

    private void publishUserLoginFailed(
            User user, String email, LoginFailureReason reason, LoginMethod loginMethod) {
        UserEventMetadata metadata = UserEventMetadata.create(UserLoginFailedEvent.EVENT_TYPE);
        kafkaNotificationService.publishUserLoginFailed(UserLoginFailedEvent.builder()
                .eventId(metadata.eventId())
                .eventType(metadata.eventType())
                .eventVersion(metadata.eventVersion())
                .correlationId(metadata.correlationId())
                .userId(user != null ? user.getId() : null)
                .email(email)
                .reason(reason.name())
                .loginMethod(loginMethod.name())
                .occurredAt(metadata.occurredAt())
                .build());
    }

    private void publishUserSuspiciousActivity(
            User user, String reason, LoginMethod loginMethod) {
        UserEventMetadata metadata = UserEventMetadata.create(UserSuspiciousActivityEvent.EVENT_TYPE);
        kafkaNotificationService.publishUserSuspiciousActivity(
                UserSuspiciousActivityEvent.builder()
                        .eventId(metadata.eventId())
                        .eventType(metadata.eventType())
                        .eventVersion(metadata.eventVersion())
                        .correlationId(metadata.correlationId())
                        .userId(user != null ? user.getId() : null)
                        .email(user != null ? user.getEmail() : null)
                        .reason(reason)
                        .loginMethod(loginMethod.name())
                        .occurredAt(metadata.occurredAt())
                        .build());
    }
}
