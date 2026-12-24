package com.pulsepay.user.service;

import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.constants.CleanupScheduleConstants;
import com.pulsepay.user.entity.RefreshToken;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.exception.InvalidTokenException;
import com.pulsepay.user.repository.RefreshTokenRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Service managing refresh token lifecycle including creation, validation, revocation, and scheduled cleanup.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class RefreshTokenService {

	private final RefreshTokenRepository refreshTokenRepository;

	@Value("${jwt.refresh-token.expiration}")
	private long refreshTokenExpiration;

	/** Creates an independent refresh token to support concurrent user sessions. */
	public RefreshToken create(User user) {
		return refreshTokenRepository.save(RefreshToken.builder().token(UUID.randomUUID().toString()).user(user)
				.expiresAt(Instant.now().plusMillis(refreshTokenExpiration)).revoked(false).build());
	}

	/** Finds the refresh token by value and validates it is neither revoked nor expired. */
	@Transactional(readOnly = true)
	public RefreshToken findAndValidate(String token) {
		RefreshToken rt = refreshTokenRepository.findByToken(token)
				.orElseThrow(() -> new InvalidTokenException(ApiMessages.REFRESH_TOKEN_NOT_FOUND));
		if (rt.isRevoked())
			throw new InvalidTokenException(ApiMessages.REFRESH_TOKEN_REVOKED);
		if (rt.isExpired())
			throw new InvalidTokenException(ApiMessages.REFRESH_TOKEN_EXPIRED);
		return rt;
	}

	/** Revokes the specific refresh token by setting its revoked flag to true. */
	public void revokeByToken(String token) {
		if (token == null || token.isBlank())
			return;
		refreshTokenRepository.findByToken(token).ifPresent(rt -> {
			rt.setRevoked(true);
			refreshTokenRepository.save(rt);
		});
	}

	/** Revokes all active refresh tokens belonging to the given user. */
	public void revokeAllByUser(User user) {
		refreshTokenRepository.revokeAllByUser(user);
	}

	/** Scheduled daily at 03:00 to delete all revoked and expired refresh tokens from the database. */
	@Scheduled(cron = CleanupScheduleConstants.REFRESH_TOKEN_CLEANUP_CRON)
	public void cleanup() {
		refreshTokenRepository.deleteExpiredAndRevoked();
		log.info("Cleaned up expired/revoked refresh tokens");
	}
}
