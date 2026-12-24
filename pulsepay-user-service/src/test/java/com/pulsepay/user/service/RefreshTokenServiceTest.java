package com.pulsepay.user.service;

import com.pulsepay.user.entity.RefreshToken;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.exception.InvalidTokenException;
import com.pulsepay.user.repository.RefreshTokenRepository;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(refreshTokenService, "refreshTokenExpiration", 86400000L);
        user = User.builder().id("USER-001").email("test@example.com").build();
    }

    @Test
    void create_saves_new_session_token_without_revoking_other_sessions() {
        RefreshToken saved = RefreshToken.builder()
                .token("new-token")
                .user(user)
                .expiresAt(Instant.now().plusMillis(86400000L))
                .revoked(false)
                .build();
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenReturn(saved);

        RefreshToken result = refreshTokenService.create(user);

        verify(refreshTokenRepository, never()).revokeAllByUser(user);
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken captured = captor.getValue();
        assertThat(captured.isRevoked()).isFalse();
        assertThat(captured.getExpiresAt()).isAfter(Instant.now());
        assertThat(result).isEqualTo(saved);
    }

    @Test
    void findAndValidate_valid_returns_token() {
        RefreshToken token = RefreshToken.builder()
                .token("valid-token")
                .revoked(false)
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
        when(refreshTokenRepository.findByToken("valid-token")).thenReturn(Optional.of(token));

        RefreshToken result = refreshTokenService.findAndValidate("valid-token");

        assertThat(result).isEqualTo(token);
    }

    @Test
    void findAndValidate_not_found_throws() {
        when(refreshTokenRepository.findByToken("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> refreshTokenService.findAndValidate("missing"))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void findAndValidate_revoked_throws() {
        RefreshToken token = RefreshToken.builder()
                .token("revoked-token")
                .revoked(true)
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
        when(refreshTokenRepository.findByToken("revoked-token")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> refreshTokenService.findAndValidate("revoked-token"))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void findAndValidate_expired_throws() {
        RefreshToken token = RefreshToken.builder()
                .token("expired-token")
                .revoked(false)
                .expiresAt(Instant.now().minusSeconds(3600))
                .build();
        when(refreshTokenRepository.findByToken("expired-token")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> refreshTokenService.findAndValidate("expired-token"))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void revokeByToken_found_sets_revoked() {
        RefreshToken token = RefreshToken.builder()
                .token("my-token")
                .revoked(false)
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
        when(refreshTokenRepository.findByToken("my-token")).thenReturn(Optional.of(token));

        refreshTokenService.revokeByToken("my-token");

        assertThat(token.isRevoked()).isTrue();
        verify(refreshTokenRepository).save(token);
    }

    @Test
    void revokeByToken_null_token_does_nothing() {
        refreshTokenService.revokeByToken(null);

        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void revokeByToken_blank_token_does_nothing() {
        refreshTokenService.revokeByToken("   ");

        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void revokeAllByUser_delegates_to_repo() {
        refreshTokenService.revokeAllByUser(user);

        verify(refreshTokenRepository).revokeAllByUser(user);
    }

    @Test
    void cleanup_calls_delete() {
        refreshTokenService.cleanup();

        verify(refreshTokenRepository).deleteExpiredAndRevoked();
    }
}
