package com.pulsepay.user.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.user.domain.enums.OtpStatus;
import com.pulsepay.user.domain.model.OtpSession;
import com.pulsepay.user.exception.OtpException;
import com.pulsepay.user.exception.RateLimitException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Service managing OTP lifecycle including dispatch, verification, rate-limiting, and invalidation using Redis sessions.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OtpService {

    private final TwilioVerifyService twilioVerifyService;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    private static final String PREFIX = "otp:session:";

    @Value("${otp.ttl-seconds:300}")
    private long ttlSeconds;

    @Value("${otp.rate-limit-window:60}")
    private long rateLimitWindow;

    @Value("${otp.max-attempts:3}")
    private int maxAttempts;

    /** Sends an OTP to the specified phone number, enforcing rate limits and storing the session in Redis. */
    public void sendOtp(String phoneNumber) {
        String key = PREFIX + phoneNumber;
        String existing = redis.opsForValue().get(key);

        if (existing != null) {
            OtpSession session = deserialize(existing);
            if (session.getStatus() == OtpStatus.PENDING) {
                Long ttl = redis.getExpire(key, TimeUnit.SECONDS);
                long elapsed = ttlSeconds - (ttl != null ? ttl : 0);
                if (elapsed < rateLimitWindow) {
                    throw new RateLimitException("Please wait " + (rateLimitWindow - elapsed) + "s before requesting a new OTP");
                }
            }
        }

        String sid = twilioVerifyService.sendOtp(phoneNumber);
        OtpSession session = OtpSession.builder()
                .phoneNumber(phoneNumber).twilioSid(sid)
                .status(OtpStatus.PENDING).sentAt(Instant.now()).attemptCount(0)
                .build();
        redis.opsForValue().set(key, serialize(session), Duration.ofSeconds(ttlSeconds));
    }

    /** Verifies the OTP code for the given phone number, tracking attempt counts, and returns true on success. */
    public boolean verifyOtp(String phoneNumber, String code) {
        String key = PREFIX + phoneNumber;
        String data = redis.opsForValue().get(key);

        if (data == null) throw new OtpException("OTP has expired or was not found. Please request a new one.");

        OtpSession session = deserialize(data);
        if (session.getStatus() != OtpStatus.PENDING) throw new OtpException("OTP is no longer valid.");
        if (session.getAttemptCount() >= maxAttempts) {
            redis.delete(key);
            throw new OtpException("Too many failed attempts. Please request a new OTP.");
        }

        boolean verified = twilioVerifyService.verifyOtp(phoneNumber, code);

        if (verified) {
            session.setStatus(OtpStatus.VERIFIED);
            redis.opsForValue().set(key, serialize(session), Duration.ofMinutes(2));
        } else {
            session.setAttemptCount(session.getAttemptCount() + 1);
            Long ttl = redis.getExpire(key, TimeUnit.SECONDS);
            redis.opsForValue().set(key, serialize(session), Duration.ofSeconds(ttl != null && ttl > 0 ? ttl : ttlSeconds));
        }
        return verified;
    }

    /** Removes the OTP session for the given phone number from Redis. */
    public void invalidate(String phoneNumber) {
        redis.delete(PREFIX + phoneNumber);
    }

    /** Serialises an OtpSession object to its JSON string representation. */
    private String serialize(OtpSession s) {
        try { return objectMapper.writeValueAsString(s); }
        catch (JsonProcessingException e) { throw new IllegalStateException("OTP serialize failed", e); }
    }

    /** Deserialises a JSON string back into an OtpSession object. */
    private OtpSession deserialize(String json) {
        try { return objectMapper.readValue(json, OtpSession.class); }
        catch (JsonProcessingException e) { throw new IllegalStateException("OTP deserialize failed", e); }
    }
}
