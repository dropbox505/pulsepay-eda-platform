package com.pulsepay.user.service;

import com.pulsepay.user.domain.entity.PasswordResetToken;
import com.pulsepay.user.domain.entity.User;
import com.pulsepay.user.domain.repository.PasswordResetTokenRepository;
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
 * Service managing password reset token creation, validation, usage tracking, and scheduled cleanup.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PasswordResetService {

	private final PasswordResetTokenRepository tokenRepository;

	@Value("${password-reset.token-expiry-minutes:60}")
	private long tokenExpiryMinutes;

	/** Invalidates any existing unused tokens for the user and creates a new time-limited reset token. */
	public PasswordResetToken createToken(User user) {
		tokenRepository.invalidateAllByUser(user);
		return tokenRepository.save(PasswordResetToken.builder().token(UUID.randomUUID().toString()).user(user)
				.expiresAt(Instant.now().plusSeconds(tokenExpiryMinutes * 60)).used(false).build());
	}

	/** Finds the password reset token by value and validates it is unused and not expired. */
	@Transactional(readOnly = true)
	public PasswordResetToken findAndValidate(String token) {
		PasswordResetToken prt = tokenRepository.findByToken(token)
				.orElseThrow(() -> new InvalidTokenException("Password reset token not found or already used"));
		if (prt.isUsed())
			throw new InvalidTokenException("This reset token has already been used");
		if (prt.isExpired())
			throw new InvalidTokenException("Reset token has expired. Please request a new one.");
		return prt;
	}

	/** Marks the given password reset token as used to prevent re-use. */
	public void markUsed(PasswordResetToken token) {
		token.setUsed(true);
		tokenRepository.save(token);
	}

	/** Scheduled daily at 04:00 to delete all expired and used password reset tokens from the database. */
	@Scheduled(cron = "0 0 4 * * *")
	public void cleanup() {
		tokenRepository.deleteExpiredAndUsed();
		log.info("Cleaned up expired/used password reset tokens");
	}
}
