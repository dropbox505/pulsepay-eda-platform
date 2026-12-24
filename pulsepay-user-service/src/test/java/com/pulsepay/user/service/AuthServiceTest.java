package com.pulsepay.user.service;

import com.pulsepay.user.constants.RedisKeyPrefixes;
import com.pulsepay.user.dto.request.*;
import com.pulsepay.user.dto.response.AuthResponse;
import com.pulsepay.user.dto.response.OtpSentResponse;
import com.pulsepay.user.entity.PasswordResetToken;
import com.pulsepay.user.entity.RefreshToken;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.enums.UserStatus;
import com.pulsepay.user.exception.InvalidCredentialsException;
import com.pulsepay.user.exception.InvalidTokenException;
import com.pulsepay.user.exception.UserNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService Unit Tests")
class AuthServiceTest {

    @Mock private UserService userService;
    @Mock private OtpService otpService;
    @Mock private JwtService jwtService;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private PasswordResetService passwordResetService;
    @Mock private PasswordResetEmailDeliveryService passwordResetEmailDeliveryService;
    @Mock private KafkaNotificationService kafkaNotificationService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOps;

    @InjectMocks
    private AuthService authService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authService, "otpTtlSeconds", 300L);
        ReflectionTestUtils.setField(authService, "passwordResetTokenExpiryMinutes", 60L);
        ReflectionTestUtils.setField(authService, "passwordResetRateLimitSeconds", 60L);
        ReflectionTestUtils.setField(authService, "blacklistGraceSeconds", 60L);
        lenient().when(redis.opsForValue()).thenReturn(valueOps);
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private User buildUser(UserStatus status) {
        return User.builder()
                .id(UUID.randomUUID().toString())
                .firstName("Test")
                .lastName("User")
                .email("test@example.com")
                .phoneNumber("+919876543210")
                .passwordHash("$2a$12$hashed")
                .status(status)
                .emailVerified(true)
                .phoneVerified(true)
                .build();
    }

    private RefreshToken buildRefreshToken(User user) {
        return RefreshToken.builder()
                .id(UUID.randomUUID().toString())
                .token(UUID.randomUUID().toString())
                .user(user)
                .expiresAt(Instant.now().plusSeconds(604_800))
                .revoked(false)
                .build();
    }

    private PasswordResetToken buildPasswordResetToken(User user) {
        return PasswordResetToken.builder()
                .id(UUID.randomUUID().toString())
                .tokenHash(UUID.randomUUID().toString())
                .user(user)
                .expiresAt(Instant.now().plusSeconds(3_600))
                .used(false)
                .build();
    }

    // ─── login ───────────────────────────────────────────────────────────────

    @Test
    @DisplayName("login: success → returns AuthResponse with tokens")
    void login_success_returnsAuthResponse() {
        User user = buildUser(UserStatus.ACTIVE);
        RefreshToken rt = buildRefreshToken(user);
        LoginRequest req = new LoginRequest("test@example.com", "P@ssw0rd!");

        when(userService.findByEmail("test@example.com")).thenReturn(user);
        when(passwordEncoder.matches("P@ssw0rd!", user.getPasswordHash())).thenReturn(true);
        when(jwtService.generateAccessToken(user)).thenReturn("access-token-abc");
        when(refreshTokenService.create(user)).thenReturn(rt);
        doNothing().when(kafkaNotificationService).publishUserLoginSuccess(any());

        AuthResponse response = authService.login(req);

        assertNotNull(response);
        assertEquals("access-token-abc", response.accessToken());
        assertEquals(rt.getToken(), response.refreshToken());
        assertEquals(user.getId(), response.userId());
        assertEquals(user.getEmail(), response.email());
        verify(kafkaNotificationService).publishUserLoginSuccess(any());
    }

    @Test
    @DisplayName("login: invalid password → throws InvalidCredentialsException")
    void login_invalidPassword_throwsInvalidCredentials() {
        User user = buildUser(UserStatus.ACTIVE);
        LoginRequest req = new LoginRequest("test@example.com", "wrongPassword");

        when(userService.findByEmail("test@example.com")).thenReturn(user);
        when(passwordEncoder.matches("wrongPassword", user.getPasswordHash())).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> authService.login(req));
        verify(refreshTokenService, never()).create(any());
    }

    @Test
    @DisplayName("login: user not found → throws InvalidCredentialsException")
    void login_userNotFound_throwsInvalidCredentials() {
        LoginRequest req = new LoginRequest("unknown@example.com", "P@ssw0rd!");
        when(userService.findByEmail("unknown@example.com"))
                .thenThrow(new UserNotFoundException("No account found"));

        assertThrows(InvalidCredentialsException.class, () -> authService.login(req));
    }

    @Test
    @DisplayName("login: suspended user → throws InvalidCredentialsException")
    void login_suspendedUser_throwsInvalidCredentials() {
        User user = buildUser(UserStatus.SUSPENDED);
        LoginRequest req = new LoginRequest("test@example.com", "P@ssw0rd!");

        when(userService.findByEmail("test@example.com")).thenReturn(user);
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);

        assertThrows(InvalidCredentialsException.class, () -> authService.login(req));
    }

    @Test
    @DisplayName("login: pending-verification user → throws InvalidCredentialsException")
    void login_pendingUser_throwsInvalidCredentials() {
        User user = buildUser(UserStatus.PENDING_VERIFICATION);
        LoginRequest req = new LoginRequest("test@example.com", "P@ssw0rd!");

        when(userService.findByEmail("test@example.com")).thenReturn(user);
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);

        assertThrows(InvalidCredentialsException.class, () -> authService.login(req));
    }

    // ─── logout ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("logout: with jti → blacklists token in Redis")
    void logout_withJti_blacklistsToken() {
        String jti = "jti-blacklist-test";
        User user = buildUser(UserStatus.ACTIVE);

        when(userService.findOptionalById(user.getId())).thenReturn(Optional.of(user));
        doNothing().when(kafkaNotificationService).publishUserLogout(any());

        authService.logout(null, jti, user.getId());

        verify(valueOps).set(eq(RedisKeyPrefixes.TOKEN_BLACKLIST + jti),
                eq(RedisKeyPrefixes.TOKEN_BLACKLISTED_VALUE), any(java.time.Duration.class));
    }

    @Test
    @DisplayName("logout: without jti → does not write to Redis")
    void logout_withoutJti_doesNotBlacklist() {
        User user = buildUser(UserStatus.ACTIVE);

        when(userService.findOptionalById(user.getId())).thenReturn(Optional.of(user));
        doNothing().when(kafkaNotificationService).publishUserLogout(any());

        authService.logout(null, null, user.getId());

        verify(valueOps, never()).set(anyString(), anyString(), any(java.time.Duration.class));
    }

    @Test
    @DisplayName("logout: with refresh token → revokes the refresh token")
    void logout_withRefreshToken_revokesToken() {
        LogoutRequest req = new LogoutRequest("refresh-token-to-revoke");
        User user = buildUser(UserStatus.ACTIVE);

        when(userService.findOptionalById(user.getId())).thenReturn(Optional.of(user));
        doNothing().when(kafkaNotificationService).publishUserLogout(any());

        authService.logout(req, null, user.getId());

        verify(refreshTokenService).revokeByToken("refresh-token-to-revoke");
    }

    @Test
    @DisplayName("logout: publishes UserLogoutEvent to Kafka")
    void logout_publishesKafkaEvent() {
        User user = buildUser(UserStatus.ACTIVE);

        when(userService.findOptionalById(user.getId())).thenReturn(Optional.of(user));
        doNothing().when(kafkaNotificationService).publishUserLogout(any());

        authService.logout(null, "some-jti", user.getId());

        verify(kafkaNotificationService).publishUserLogout(
                argThat(e -> "test@example.com".equals(e.email()) && "SINGLE".equals(e.logoutMethod())));
    }

    @Test
    @DisplayName("logout: null user ID → no Kafka event published")
    void logout_nullUserId_noKafkaEvent() {
        authService.logout(null, null, null);
        verify(kafkaNotificationService, never()).publishUserLogout(any());
    }

    @Test
    @DisplayName("logout: user missing → completes without publishing an event")
    void logout_userMissing_doesNotPublishEvent() {
        when(userService.findOptionalById("missing-user")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> authService.logout(null, null, "missing-user"));

        verify(kafkaNotificationService, never()).publishUserLogout(any());
    }

    // ─── logoutAll ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("logoutAll: blacklists jti, revokes all tokens, publishes Kafka event")
    void logoutAll_revokesAllAndPublishesEvent() {
        User user = buildUser(UserStatus.ACTIVE);
        String jti = "jti-all-devices";

        when(userService.findById(user.getId())).thenReturn(user);
        doNothing().when(kafkaNotificationService).publishUserLogout(any());

        authService.logoutAll(user.getId(), jti);

        verify(valueOps).set(eq(RedisKeyPrefixes.TOKEN_BLACKLIST + jti),
                eq(RedisKeyPrefixes.TOKEN_BLACKLISTED_VALUE), any(java.time.Duration.class));
        verify(refreshTokenService).revokeAllByUser(user);
        verify(kafkaNotificationService).publishUserLogout(
                argThat(e -> "ALL_DEVICES".equals(e.logoutMethod())));
    }

    @Test
    @DisplayName("logoutAll: null jti → skips Redis blacklist but still revokes tokens")
    void logoutAll_nullJti_stillRevokesTokens() {
        User user = buildUser(UserStatus.ACTIVE);

        when(userService.findById(user.getId())).thenReturn(user);
        doNothing().when(kafkaNotificationService).publishUserLogout(any());

        authService.logoutAll(user.getId(), null);

        verify(valueOps, never()).set(anyString(), anyString(), any(java.time.Duration.class));
        verify(refreshTokenService).revokeAllByUser(user);
    }

    // ─── forgotPassword ──────────────────────────────────────────────────────

    @Test
    @DisplayName("forgotPassword: existing user → emails a reset link and publishes Kafka event")
    void forgotPassword_existingUser_createsTokenAndPublishesEvent() {
        ForgotPasswordRequest req = new ForgotPasswordRequest("test@example.com");
        User user = buildUser(UserStatus.ACTIVE);

        when(userService.findByEmail("test@example.com")).thenReturn(user);
        when(valueOps.setIfAbsent(
                eq(RedisKeyPrefixes.PASSWORD_RESET_RATE_LIMIT + user.getId()),
                eq(RedisKeyPrefixes.TOKEN_BLACKLISTED_VALUE),
                eq(java.time.Duration.ofSeconds(60)))).thenReturn(true);
        when(passwordResetService.createToken(user)).thenReturn("reset-token");
        doNothing().when(kafkaNotificationService).publishPasswordReset(any());

        assertDoesNotThrow(() -> authService.forgotPassword(req));

        verify(passwordResetService).createToken(user);
        verify(passwordResetEmailDeliveryService).sendResetLink(
                user.getEmail(), user.getFullName(), "reset-token", 60);
        verify(kafkaNotificationService).publishPasswordReset(any());
    }

    @Test
    @DisplayName("forgotPassword: active cooldown does not issue another reset link")
    void forgotPassword_rateLimited_doesNotCreateToken() {
        ForgotPasswordRequest req = new ForgotPasswordRequest("test@example.com");
        User user = buildUser(UserStatus.ACTIVE);
        when(userService.findByEmail(req.email())).thenReturn(user);
        when(valueOps.setIfAbsent(anyString(), anyString(), any(java.time.Duration.class))).thenReturn(false);

        assertDoesNotThrow(() -> authService.forgotPassword(req));

        verify(passwordResetService, never()).createToken(any());
        verifyNoInteractions(passwordResetEmailDeliveryService);
    }

    @Test
    @DisplayName("forgotPassword: unknown email → silently returns without publishing event")
    void forgotPassword_unknownEmail_silentlyReturns() {
        ForgotPasswordRequest req = new ForgotPasswordRequest("unknown@example.com");
        when(userService.findByEmail("unknown@example.com"))
                .thenThrow(new UserNotFoundException("not found"));

        assertDoesNotThrow(() -> authService.forgotPassword(req));
        verify(kafkaNotificationService, never()).publishPasswordReset(any());
        verify(passwordResetService, never()).createToken(any());
        verifyNoInteractions(passwordResetEmailDeliveryService);
    }

    // ─── sendOtp ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("sendOtp: delegates to OtpService and returns OtpSentResponse")
    void sendOtp_delegatesToOtpService() {
        SendOtpRequest req = new SendOtpRequest("+919876543210");
        doNothing().when(otpService).sendOtp("+919876543210");

        OtpSentResponse response = authService.sendOtp(req);

        verify(otpService).sendOtp("+919876543210");
        assertNotNull(response);
        assertEquals("+919876543210", response.phoneNumber());
        assertEquals("OTP sent successfully", response.message());
        assertEquals(300, response.expiresIn());
    }

    // ─── isTokenBlacklisted ──────────────────────────────────────────────────

    @Test
    @DisplayName("isTokenBlacklisted: returns true when key exists in Redis")
    void isTokenBlacklisted_returnsTrueWhenKeyExists() {
        when(redis.hasKey(RedisKeyPrefixes.TOKEN_BLACKLIST + "test-jti")).thenReturn(true);
        assertTrue(authService.isTokenBlacklisted("test-jti"));
    }

    @Test
    @DisplayName("isTokenBlacklisted: returns false when key absent from Redis")
    void isTokenBlacklisted_returnsFalseWhenKeyAbsent() {
        when(redis.hasKey(RedisKeyPrefixes.TOKEN_BLACKLIST + "test-jti")).thenReturn(false);
        assertFalse(authService.isTokenBlacklisted("test-jti"));
    }

    @Test
    @DisplayName("isTokenBlacklisted: returns false when Redis returns null")
    void isTokenBlacklisted_returnsFalseWhenRedisNull() {
        when(redis.hasKey(RedisKeyPrefixes.TOKEN_BLACKLIST + "test-jti")).thenReturn(null);
        assertFalse(authService.isTokenBlacklisted("test-jti"));
    }

    // ─── refreshToken ────────────────────────────────────────────────────────

    @Test
    @DisplayName("refreshToken: valid refresh token → returns new AuthResponse")
    void refreshToken_validToken_returnsNewAuthResponse() {
        User user = buildUser(UserStatus.ACTIVE);
        RefreshToken existingRt = buildRefreshToken(user);
        RefreshToken newRt = buildRefreshToken(user);
        RefreshTokenRequest req = new RefreshTokenRequest(existingRt.getToken());

        when(refreshTokenService.findAndValidate(existingRt.getToken())).thenReturn(existingRt);
        when(jwtService.generateAccessToken(user)).thenReturn("new-access-token");
        when(refreshTokenService.create(user)).thenReturn(newRt);

        AuthResponse response = authService.refreshToken(req);

        assertEquals("new-access-token", response.accessToken());
        assertEquals(newRt.getToken(), response.refreshToken());
        assertEquals(user.getId(), response.userId());
    }

    // ─── login: DELETED status ────────────────────────────────────────────────

    @Test
    @DisplayName("login: DELETED user → throws InvalidCredentialsException")
    void login_deletedUser_isRejected() {
        User user = buildUser(UserStatus.DELETED);
        LoginRequest req = new LoginRequest("test@example.com", "P@ssw0rd!");

        when(userService.findByEmail("test@example.com")).thenReturn(user);
        when(passwordEncoder.matches("P@ssw0rd!", user.getPasswordHash())).thenReturn(true);

        assertThrows(InvalidCredentialsException.class, () -> authService.login(req));
        verify(jwtService, never()).generateAccessToken(any());
        verify(refreshTokenService, never()).create(any());
    }

    // ─── refreshToken: expired / revoked ──────────────────────────────────────

    @Test
    @DisplayName("refreshToken: expired refresh token → throws InvalidTokenException")
    void refreshToken_expiredToken_throwsInvalidTokenException() {
        RefreshTokenRequest req = new RefreshTokenRequest("expired-refresh-token");
        when(refreshTokenService.findAndValidate("expired-refresh-token"))
                .thenThrow(new InvalidTokenException("Refresh token has expired. Please login again."));

        assertThrows(InvalidTokenException.class, () -> authService.refreshToken(req));
    }

    @Test
    @DisplayName("refreshToken: revoked refresh token → throws InvalidTokenException")
    void refreshToken_revokedToken_throwsInvalidTokenException() {
        RefreshTokenRequest req = new RefreshTokenRequest("revoked-refresh-token");
        when(refreshTokenService.findAndValidate("revoked-refresh-token"))
                .thenThrow(new InvalidTokenException("Refresh token has been revoked"));

        assertThrows(InvalidTokenException.class, () -> authService.refreshToken(req));
    }

    @Test
    @DisplayName("refreshToken: inactive user → throws InvalidTokenException")
    void refreshToken_inactiveUser_isRejected() {
        User user = buildUser(UserStatus.DELETED);
        RefreshToken refreshToken = buildRefreshToken(user);
        RefreshTokenRequest req = new RefreshTokenRequest(refreshToken.getToken());
        when(refreshTokenService.findAndValidate(refreshToken.getToken())).thenReturn(refreshToken);

        assertThrows(InvalidTokenException.class, () -> authService.refreshToken(req));
        verify(jwtService, never()).generateAccessToken(any());
        verify(refreshTokenService, never()).create(any());
    }

    // ─── resetPassword ────────────────────────────────────────────────────────

    @Test
    @DisplayName("resetPassword: valid token → encodes new password, marks token used, revokes all refresh tokens")
    void resetPassword_success_encodesPasswordAndRevokesAllRefreshTokens() {
        User user = buildUser(UserStatus.ACTIVE);
        PasswordResetToken prt = buildPasswordResetToken(user);
        ResetPasswordRequest req = new ResetPasswordRequest("raw-reset-token", "NewP@ss1!", "NewP@ss1!");

        when(passwordResetService.findAndValidate("raw-reset-token")).thenReturn(prt);
        when(passwordEncoder.encode("NewP@ss1!")).thenReturn("$2a$12$new-hash");
        doNothing().when(passwordResetService).markUsed(prt);

        assertDoesNotThrow(() -> authService.resetPassword(req));

        assertEquals("$2a$12$new-hash", user.getPasswordHash());
        verify(passwordResetService).markUsed(prt);
        verify(refreshTokenService).revokeAllByUser(user);
    }

    @Test
    @DisplayName("resetPassword: invalid/expired token → throws InvalidTokenException, password not encoded")
    void resetPassword_invalidToken_throwsInvalidTokenException() {
        ResetPasswordRequest req = new ResetPasswordRequest("bad-token", "NewP@ss1!", "NewP@ss1!");
        when(passwordResetService.findAndValidate("bad-token"))
                .thenThrow(new InvalidTokenException("Password reset token not found or already used"));

        assertThrows(InvalidTokenException.class, () -> authService.resetPassword(req));
        verify(passwordEncoder, never()).encode(anyString());
    }

    // ─── verifyOtpAndLogin ────────────────────────────────────────────────────

    @Test
    @DisplayName("verifyOtpAndLogin: correct OTP + existing account → returns AuthResponse, activates phone")
    void verifyOtpAndLogin_correctOtp_returnsAuthResponseAndActivatesPhone() {
        // Build user with phoneVerified=false to exercise the activation branch
        User user = User.builder()
                .id(UUID.randomUUID().toString())
                .firstName("Test").lastName("User")
                .email("test@example.com")
                .phoneNumber("+919876543210")
                .passwordHash("$2a$12$hashed")
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(true)
                .phoneVerified(false)
                .build();
        RefreshToken rt = buildRefreshToken(user);
        VerifyOtpRequest req = new VerifyOtpRequest("+919876543210", "123456");

        when(otpService.verifyOtp("+919876543210", "123456")).thenReturn(true);
        when(userService.findByPhoneNumber("+919876543210")).thenReturn(user);
        doNothing().when(otpService).invalidate("+919876543210");
        when(jwtService.generateAccessToken(user)).thenReturn("otp-access-token");
        when(refreshTokenService.create(user)).thenReturn(rt);
        doNothing().when(kafkaNotificationService).publishUserLoginSuccess(any());

        AuthResponse resp = authService.verifyOtpAndLogin(req);

        assertNotNull(resp);
        assertEquals("otp-access-token", resp.accessToken());
        assertEquals(rt.getToken(), resp.refreshToken());
        assertTrue(user.isPhoneVerified(), "Phone must be marked verified after successful OTP");
        assertEquals(UserStatus.ACTIVE, user.getStatus(), "Status must be ACTIVE after OTP verification");
    }

    @Test
    @DisplayName("verifyOtpAndLogin: wrong OTP → throws InvalidCredentialsException, no user lookup")
    void verifyOtpAndLogin_wrongOtp_throwsInvalidCredentials() {
        VerifyOtpRequest req = new VerifyOtpRequest("+919876543210", "000000");
        when(otpService.verifyOtp("+919876543210", "000000")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> authService.verifyOtpAndLogin(req));
        verify(userService, never()).findByPhoneNumber(anyString());
    }

    @Test
    @DisplayName("verifyOtpAndLogin: valid OTP but no account → throws InvalidCredentialsException")
    void verifyOtpAndLogin_userNotFound_throwsInvalidCredentials() {
        VerifyOtpRequest req = new VerifyOtpRequest("+919876543210", "123456");
        when(otpService.verifyOtp("+919876543210", "123456")).thenReturn(true);
        when(userService.findByPhoneNumber("+919876543210"))
                .thenThrow(new UserNotFoundException("No account found for this phone number."));

        assertThrows(InvalidCredentialsException.class, () -> authService.verifyOtpAndLogin(req));
    }

    @Test
    @DisplayName("verifyOtpAndLogin: SUSPENDED user → throws InvalidCredentialsException, no tokens issued")
    void verifyOtpAndLogin_suspendedUser_throwsInvalidCredentials() {
        User user = buildUser(UserStatus.SUSPENDED);
        VerifyOtpRequest req = new VerifyOtpRequest("+919876543210", "123456");

        when(otpService.verifyOtp("+919876543210", "123456")).thenReturn(true);
        when(userService.findByPhoneNumber("+919876543210")).thenReturn(user);

        assertThrows(InvalidCredentialsException.class, () -> authService.verifyOtpAndLogin(req));
        verify(refreshTokenService, never()).create(any());
    }

    @Test
    @DisplayName("verifyOtpAndLogin: DELETED user → throws InvalidCredentialsException without activation")
    void verifyOtpAndLogin_deletedUser_isRejected() {
        User user = buildUser(UserStatus.DELETED);
        VerifyOtpRequest req = new VerifyOtpRequest("+919876543210", "123456");
        when(otpService.verifyOtp("+919876543210", "123456")).thenReturn(true);
        when(userService.findByPhoneNumber("+919876543210")).thenReturn(user);

        assertThrows(InvalidCredentialsException.class, () -> authService.verifyOtpAndLogin(req));

        assertTrue(user.isPhoneVerified());
        assertEquals(UserStatus.DELETED, user.getStatus());
        verify(refreshTokenService, never()).create(any());
    }

    // ─── logoutAll: user with no active refresh tokens ────────────────────────

    @Test
    @DisplayName("logoutAll: user with no active refresh tokens → succeeds without error")
    void logoutAll_userHasNoActiveRefreshTokens_stillSucceeds() {
        User user = buildUser(UserStatus.ACTIVE);
        // revokeAllByUser is a no-op when there are no tokens; mock does nothing by default
        when(userService.findById(user.getId())).thenReturn(user);
        doNothing().when(kafkaNotificationService).publishUserLogout(any());

        assertDoesNotThrow(() -> authService.logoutAll(user.getId(), "some-jti"));

        verify(refreshTokenService).revokeAllByUser(user);
        verify(kafkaNotificationService).publishUserLogout(any());
    }
}
