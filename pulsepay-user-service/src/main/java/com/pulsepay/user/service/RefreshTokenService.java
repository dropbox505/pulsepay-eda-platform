package com.pulsepay.user.service;

import com.pulsepay.user.domain.entity.RefreshToken;
import com.pulsepay.user.domain.entity.User;
import com.pulsepay.user.domain.repository.RefreshTokenRepository;
import com.pulsepay.user.exception.InvalidTokenException;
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

	/** Revokes any existing refresh tokens for the user and creates a new one with the configured expiry. */
	public RefreshToken create(User user) {
		refreshTokenRepository.revokeAllByUser(user);
		return refreshTokenRepository.save(RefreshToken.builder().token(UUID.randomUUID().toString()).user(user)
				.expiresAt(Instant.now().plusMillis(refreshTokenExpiration)).revoked(false).build());
	}

	/** Finds the refresh token by value and validates it is neither revoked nor expired. */
	@Transactional(readOnly = true)
	public RefreshToken findAndValidate(String token) {
		RefreshToken rt = refreshTokenRepository.findByToken(token)
				.orElseThrow(() -> new InvalidTokenException("Refresh token not found"));
		if (rt.isRevoked())
			throw new InvalidTokenException("Refresh token has been revoked");
		if (rt.isExpired())
			throw new InvalidTokenException("Refresh token has expired. Please login again.");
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
	@Scheduled(cron = "0 0 3 * * *")
	public void cleanup() {
		refreshTokenRepository.deleteExpiredAndRevoked();
		log.info("Cleaned up expired/revoked refresh tokens");
	}
}
