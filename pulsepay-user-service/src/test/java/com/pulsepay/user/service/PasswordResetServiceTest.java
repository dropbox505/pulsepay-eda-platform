package com.pulsepay.user.service;

import com.pulsepay.user.entity.PasswordResetToken;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.exception.InvalidTokenException;
import com.pulsepay.user.repository.PasswordResetTokenRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @InjectMocks
    private PasswordResetService passwordResetService;

    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(passwordResetService, "tokenExpiryMinutes", 60L);
        user = User.builder()
                .id("USER-001")
                .firstName("John")
                .lastName("Doe")
                .email("john@example.com")
                .phoneNumber("+1234567890")
                .passwordHash("hashed-password")
                .build();
    }

    @Test
    void createToken_invalidates_old_tokens_and_saves_new_with_future_expiry() {
        PasswordResetToken savedToken = PasswordResetToken.builder()
                .tokenHash("generated-hash")
                .user(user)
                .expiresAt(Instant.now().plusSeconds(3600))
                .used(false)
                .build();
        when(tokenRepository.save(any(PasswordResetToken.class))).thenReturn(savedToken);

        String rawToken = passwordResetService.createToken(user);

        verify(tokenRepository).invalidateAllByUser(user);
        ArgumentCaptor<PasswordResetToken> captor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(captor.capture());
        PasswordResetToken captured = captor.getValue();
        assertNotNull(captured.getTokenHash());
        assertNotEquals(rawToken, captured.getTokenHash());
        assertTrue(captured.getTokenHash().matches("[0-9a-f]{64}"));
        assertNotNull(captured.getExpiresAt());
        assertTrue(captured.getExpiresAt().isAfter(Instant.now()));
        assertFalse(captured.isUsed());
        assertNotNull(rawToken);
    }

    @Test
    void findAndValidate_valid_token_returns_token() {
        PasswordResetToken validToken = PasswordResetToken.builder()
                .tokenHash("hashed-reset-token")
                .user(user)
                .expiresAt(Instant.now().plusSeconds(3600))
                .used(false)
                .build();
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(validToken));

        PasswordResetToken result = passwordResetService.findAndValidate("reset-token");

        assertNotNull(result);
        verify(tokenRepository).findByTokenHash(argThat(hash -> hash.matches("[0-9a-f]{64}")));
    }

    @Test
    void findAndValidate_not_found_throws_InvalidTokenException() {
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThrows(InvalidTokenException.class,
                () -> passwordResetService.findAndValidate("missing-token"));
    }

    @Test
    void findAndValidate_already_used_throws_InvalidTokenException() {
        PasswordResetToken usedToken = PasswordResetToken.builder()
                .tokenHash("used-token-hash")
                .user(user)
                .expiresAt(Instant.now().plusSeconds(3600))
                .used(true)
                .build();
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(usedToken));

        assertThrows(InvalidTokenException.class,
                () -> passwordResetService.findAndValidate("used-token"));
    }

    @Test
    void findAndValidate_expired_throws_InvalidTokenException() {
        PasswordResetToken expiredToken = PasswordResetToken.builder()
                .tokenHash("expired-token-hash")
                .user(user)
                .expiresAt(Instant.now().minusSeconds(3600))
                .used(false)
                .build();
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(expiredToken));

        assertThrows(InvalidTokenException.class,
                () -> passwordResetService.findAndValidate("expired-token"));
    }

    @Test
    void markUsed_sets_used_true_and_saves() {
        PasswordResetToken token = PasswordResetToken.builder()
                .tokenHash("reset-token-hash")
                .user(user)
                .expiresAt(Instant.now().plusSeconds(3600))
                .used(false)
                .build();

        passwordResetService.markUsed(token);

        assertTrue(token.isUsed());
        verify(tokenRepository).save(token);
    }

    @Test
    void cleanup_calls_deleteExpiredAndUsed() {
        passwordResetService.cleanup();

        verify(tokenRepository).deleteExpiredAndUsed();
    }
}
