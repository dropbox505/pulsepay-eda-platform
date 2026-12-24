package com.pulsepay.user.service;

import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.constants.CleanupScheduleConstants;
import com.pulsepay.user.entity.PasswordResetToken;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.exception.InvalidTokenException;
import com.pulsepay.user.repository.PasswordResetTokenRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Duration;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Service managing password reset token creation, validation, usage tracking,
 * and scheduled cleanup.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PasswordResetService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final PasswordResetTokenRepository tokenRepository;

    @Value("${password-reset.token-expiry-minutes}")
    private long tokenExpiryMinutes;

    /**
     * Invalidates any existing unused tokens for the user and creates a new
     * time-limited reset token.
     */
    public String createToken(User user) {
	byte[] tokenBytes = new byte[32];
	SECURE_RANDOM.nextBytes(tokenBytes);
	String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
	tokenRepository.invalidateAllByUser(user);
	tokenRepository.save(PasswordResetToken.builder()
	        .tokenHash(hashToken(rawToken))
	        .user(user)
	        .expiresAt(Instant.now().plus(Duration.ofMinutes(tokenExpiryMinutes)))
	        .used(false)
	        .build());
	return rawToken;
    }

    /**
     * Finds the password reset token by value and validates it is unused and not
     * expired.
     */
    @Transactional(readOnly = true)
    public PasswordResetToken findAndValidate(String token) {
	PasswordResetToken prt = tokenRepository.findByTokenHash(hashToken(token))
		.orElseThrow(() -> new InvalidTokenException(ApiMessages.PASSWORD_RESET_TOKEN_NOT_FOUND));
	if (prt.isUsed())
	    throw new InvalidTokenException(ApiMessages.PASSWORD_RESET_TOKEN_USED);
	if (prt.isExpired())
	    throw new InvalidTokenException(ApiMessages.PASSWORD_RESET_TOKEN_EXPIRED);
	return prt;
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    /** Marks the given password reset token as used to prevent re-use. */
    public void markUsed(PasswordResetToken token) {
	token.setUsed(true);
	tokenRepository.save(token);
    }

    /**
     * Scheduled daily at 04:00 to delete all expired and used password reset tokens
     * from the database.
     */
    @Scheduled(cron = CleanupScheduleConstants.PASSWORD_RESET_CLEANUP_CRON)
    public void cleanup() {
	tokenRepository.deleteExpiredAndUsed();
	log.info("Cleaned up expired/used password reset tokens");
    }
}
