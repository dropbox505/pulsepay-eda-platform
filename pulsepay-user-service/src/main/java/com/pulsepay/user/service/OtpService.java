package com.pulsepay.user.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.constants.OtpConstants;
import com.pulsepay.user.constants.RedisKeyPrefixes;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.enums.OtpStatus;
import com.pulsepay.user.exception.OtpException;
import com.pulsepay.user.exception.RateLimitException;
import com.pulsepay.user.exception.UserNotFoundException;
import com.pulsepay.user.model.OtpSession;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Service managing OTP lifecycle including dispatch, verification,
 * rate-limiting, and invalidation using Redis sessions.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
public class OtpService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final PasswordEncoder passwordEncoder;
    private final UserService userService;
    private final TwilioSmsService twilioSmsService;
    private final EmailOtpDeliveryService emailOtpDeliveryService;

    @Value("${otp.ttl-seconds}")
    private long otpTtlSeconds;

    @Value("${otp.verified-session-ttl-seconds}")
    private long verifiedSessionTtlSeconds;

    @Value("${otp.rate-limit-window}")
    private long rateLimitWindow;

    @Value("${otp.max-attempts}")
    private int maxAttempts;

    @Value("${otp.email-ttl-seconds:300}")
    private long emailOtpTtlSeconds;

    /**
     * Sends an OTP to the specified phone number, enforcing rate limits and storing
     * the session in Redis.
     */
    public void sendOtp(String phoneNumber) {
	String key = RedisKeyPrefixes.OTP_SESSION + phoneNumber;
	enforceResendCooldown(key);

	String otp = generateOtp();
	String userName = findFirstName(phoneNumber);
	twilioSmsService.sendOtp(phoneNumber,
			OtpMessageFormatter.format(userName, otp, Duration.ofSeconds(otpTtlSeconds)));

	OtpSession session = OtpSession.builder().phoneNumber(phoneNumber).otpHash(passwordEncoder.encode(otp))
		.status(OtpStatus.PENDING).sentAt(Instant.now()).attemptCount(0).build();
	redis.opsForValue().set(key, serialize(session), Duration.ofSeconds(otpTtlSeconds));
    }

    /**
     * Verifies the OTP code for the given phone number, tracking attempt counts,
     * and returns true on success.
     */
    public boolean verifyOtp(String phoneNumber, String code) {
	String key = RedisKeyPrefixes.OTP_SESSION + phoneNumber;
	String data = redis.opsForValue().get(key);

	if (data == null)
	    throw new OtpException(ApiMessages.OTP_EXPIRED_OR_NOT_FOUND);

	return verifySession(key, code, deserialize(data));
    }

    /** Sends an independently tracked OTP to the user's registered email address. */
    public void sendEmailOtp(String email) {
        User user;
        try {
            user = userService.findByEmail(email);
        } catch (UserNotFoundException ex) {
            return;
        }
        if (user.isEmailVerified()) {
            return;
        }

        String key = RedisKeyPrefixes.EMAIL_OTP_SESSION + user.getId();
        String existing = redis.opsForValue().get(key);
        if (existing != null) {
            OtpSession session = deserialize(existing);
            if (!user.getId().equals(session.getUserId())
                    || !user.getEmail().equalsIgnoreCase(session.getEmailAddress())) {
                redis.delete(key);
            }
        }

        try {
            enforceResendCooldown(key);
        } catch (RateLimitException ex) {
            return;
        }

        String otp = generateOtp();
        int validMinutes = Math.toIntExact((emailOtpTtlSeconds + 59) / 60);
        emailOtpDeliveryService.sendOtp(user.getEmail(), user.getFullName(), otp, validMinutes);

        OtpSession session = OtpSession.builder()
                .userId(user.getId())
                .emailAddress(user.getEmail())
                .otpHash(passwordEncoder.encode(otp))
                .status(OtpStatus.PENDING)
                .sentAt(Instant.now())
                .attemptCount(0)
                .build();
        redis.opsForValue().set(key, serialize(session), Duration.ofSeconds(emailOtpTtlSeconds));
    }

    /** Verifies an email OTP and marks only the user's email address as verified. */
    public boolean verifyEmailOtp(String email, String code) {
        User user;
        try {
            user = userService.findByEmail(email);
        } catch (UserNotFoundException ex) {
            return false;
        }
        if (user.isEmailVerified()) {
            return false;
        }

        String key = RedisKeyPrefixes.EMAIL_OTP_SESSION + user.getId();
        String data = redis.opsForValue().get(key);
        if (data == null) {
            throw new OtpException(ApiMessages.OTP_EXPIRED_OR_NOT_FOUND);
        }

        OtpSession session = deserialize(data);
        if (!user.getId().equals(session.getUserId())
                || !user.getEmail().equalsIgnoreCase(session.getEmailAddress())) {
            redis.delete(key);
            throw new OtpException(ApiMessages.OTP_EXPIRED_OR_NOT_FOUND);
        }

        boolean verified = verifySession(key, code, session);
        if (verified) {
            userService.markEmailVerified(user.getId(), user.getEmail());
            redis.delete(key);
        }
        return verified;
    }

    /** Sends a fresh email OTP subject to the same cooldown as the initial send. */
    public void resendEmailOtp(String email) {
        sendEmailOtp(email);
    }

    private boolean verifySession(String key, String code, OtpSession session) {
	if (session.getStatus() != OtpStatus.PENDING)
	    throw new OtpException(ApiMessages.OTP_NO_LONGER_VALID);
	if (session.getAttemptCount() >= maxAttempts) {
	    redis.delete(key);
	    redis.delete(RedisKeyPrefixes.OTP_ATTEMPT_COUNT + key);
	    throw new OtpException(ApiMessages.OTP_TOO_MANY_ATTEMPTS);
	}

	boolean verified = code != null && session.getOtpHash() != null
		&& passwordEncoder.matches(code, session.getOtpHash());

	if (verified) {
	    session.setStatus(OtpStatus.VERIFIED);
	    redis.delete(RedisKeyPrefixes.OTP_ATTEMPT_COUNT + key);
	    redis.opsForValue().set(key, serialize(session), Duration.ofSeconds(verifiedSessionTtlSeconds));
	} else {
	    session.setAttemptCount(incrementAttemptCount(key, session));
	    Long ttlMillis = redis.getExpire(key, TimeUnit.MILLISECONDS);
	    if (ttlMillis != null && ttlMillis > 0) {
		redis.opsForValue().set(key, serialize(session), Duration.ofMillis(ttlMillis));
	    } else {
		redis.delete(key);
	    }
	}
	return verified;
    }

    private int incrementAttemptCount(String sessionKey, OtpSession session) {
        String attemptKey = RedisKeyPrefixes.OTP_ATTEMPT_COUNT + sessionKey;
        Long ttlMillis = redis.getExpire(sessionKey, TimeUnit.MILLISECONDS);
        if (ttlMillis == null || ttlMillis <= 0) {
            redis.delete(sessionKey);
            throw new OtpException(ApiMessages.OTP_EXPIRED_OR_NOT_FOUND);
        }

        Boolean initialized = redis.opsForValue().setIfAbsent(
                attemptKey, Integer.toString(session.getAttemptCount()), Duration.ofMillis(ttlMillis));
        if (initialized == null) {
            throw new IllegalStateException("Could not initialize OTP attempt counter");
        }
        Long attempts = redis.opsForValue().increment(attemptKey);
        if (attempts == null) {
            throw new IllegalStateException("Could not increment OTP attempt counter");
        }
        if (attempts >= maxAttempts) {
            redis.delete(sessionKey);
            redis.delete(attemptKey);
            throw new OtpException(ApiMessages.OTP_TOO_MANY_ATTEMPTS);
        }
        return Math.toIntExact(attempts);
    }

    private void enforceResendCooldown(String sessionKey) {
        String cooldownKey = RedisKeyPrefixes.OTP_RATE_LIMIT + sessionKey;
        Boolean acquired = redis.opsForValue().setIfAbsent(
                cooldownKey, RedisKeyPrefixes.TOKEN_BLACKLISTED_VALUE, Duration.ofSeconds(rateLimitWindow));
        if (acquired == null) {
            throw new IllegalStateException("Could not establish OTP resend cooldown");
        }
        if (acquired) {
            return;
        }
        Long ttl = redis.getExpire(cooldownKey, TimeUnit.SECONDS);
        long retryAfter = ttl == null || ttl <= 0 ? rateLimitWindow : ttl;
        throw new RateLimitException(ApiMessages.OTP_RATE_LIMIT.formatted(retryAfter));
    }

    /** Removes the OTP session for the given phone number from Redis. */
    public void invalidate(String phoneNumber) {
	redis.delete(RedisKeyPrefixes.OTP_SESSION + phoneNumber);
    }

    private String findFirstName(String phoneNumber) {
	try {
	    User user = userService.findByPhoneNumber(phoneNumber);
	    return user.getFirstName();
	} catch (UserNotFoundException ex) {
	    return ApiMessages.DEFAULT_CUSTOMER_NAME;
	}
    }

    private String generateOtp() {
	return String.format(Locale.ROOT, "%0" + OtpConstants.CODE_LENGTH + "d",
			SECURE_RANDOM.nextInt(OtpConstants.GENERATION_UPPER_BOUND));
    }

    /** Serialises an OtpSession object to its JSON string representation. */
    private String serialize(OtpSession s) {
	try {
	    return objectMapper.writeValueAsString(s);
	} catch (JsonProcessingException e) {
	    throw new IllegalStateException(ApiMessages.OTP_SERIALIZATION_FAILED, e);
	}
    }

    /** Deserialises a JSON string back into an OtpSession object. */
    private OtpSession deserialize(String json) {
	try {
	    return objectMapper.readValue(json, OtpSession.class);
	} catch (JsonProcessingException e) {
	    throw new IllegalStateException(ApiMessages.OTP_DESERIALIZATION_FAILED, e);
	}
    }
}
