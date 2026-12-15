package com.pulsepay.user.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.user.domain.enums.OtpStatus;
import com.pulsepay.user.domain.model.OtpSession;
import com.pulsepay.user.exception.OtpException;
import com.pulsepay.user.exception.RateLimitException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OtpServiceTest {

    @Mock
    private TwilioVerifyService twilioVerifyService;

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private OtpService otpService;

    private static final String PHONE = "+1234567890";
    private static final String KEY = "otp:session:" + PHONE;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(valueOperations);
        ReflectionTestUtils.setField(otpService, "ttlSeconds", 300L);
        ReflectionTestUtils.setField(otpService, "rateLimitWindow", 60L);
        ReflectionTestUtils.setField(otpService, "maxAttempts", 3);
    }

    @Test
    void sendOtp_no_existing_session_calls_twilio() throws JsonProcessingException {
        when(valueOperations.get(KEY)).thenReturn(null);
        when(twilioVerifyService.sendOtp(PHONE)).thenReturn("SID-001");
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        otpService.sendOtp(PHONE);

        verify(twilioVerifyService).sendOtp(PHONE);
        verify(valueOperations).set(eq(KEY), eq("{}"), eq(Duration.ofSeconds(300)));
    }

    @Test
    void sendOtp_existing_pending_within_rate_limit_throws() throws JsonProcessingException {
        OtpSession pendingSession = OtpSession.builder()
                .phoneNumber(PHONE).twilioSid("SID-OLD")
                .status(OtpStatus.PENDING).sentAt(Instant.now()).attemptCount(0)
                .build();

        when(valueOperations.get(KEY)).thenReturn("{\"status\":\"PENDING\"}");
        when(objectMapper.readValue(anyString(), eq(OtpSession.class))).thenReturn(pendingSession);
        when(redis.getExpire(KEY, TimeUnit.SECONDS)).thenReturn(290L); // elapsed = 300-290 = 10 < 60

        assertThrows(RateLimitException.class, () -> otpService.sendOtp(PHONE));
        verifyNoInteractions(twilioVerifyService);
    }

    @Test
    void sendOtp_existing_pending_outside_rate_limit_allowed() throws JsonProcessingException {
        OtpSession pendingSession = OtpSession.builder()
                .phoneNumber(PHONE).twilioSid("SID-OLD")
                .status(OtpStatus.PENDING).sentAt(Instant.now()).attemptCount(0)
                .build();

        when(valueOperations.get(KEY)).thenReturn("{\"status\":\"PENDING\"}");
        when(objectMapper.readValue(anyString(), eq(OtpSession.class))).thenReturn(pendingSession);
        when(redis.getExpire(KEY, TimeUnit.SECONDS)).thenReturn(60L); // elapsed = 300-60 = 240 >= 60
        when(twilioVerifyService.sendOtp(PHONE)).thenReturn("SID-002");
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        assertDoesNotThrow(() -> otpService.sendOtp(PHONE));
        verify(twilioVerifyService).sendOtp(PHONE);
    }

    @Test
    void verifyOtp_session_not_found_throws() {
        when(valueOperations.get(KEY)).thenReturn(null);

        assertThrows(OtpException.class, () -> otpService.verifyOtp(PHONE, "123456"));
    }

    @Test
    void verifyOtp_non_pending_session_throws() throws JsonProcessingException {
        OtpSession verifiedSession = OtpSession.builder()
                .phoneNumber(PHONE).twilioSid("SID-001")
                .status(OtpStatus.VERIFIED).sentAt(Instant.now()).attemptCount(0)
                .build();

        when(valueOperations.get(KEY)).thenReturn("{}");
        when(objectMapper.readValue(anyString(), eq(OtpSession.class))).thenReturn(verifiedSession);

        assertThrows(OtpException.class, () -> otpService.verifyOtp(PHONE, "123456"));
    }

    @Test
    void verifyOtp_too_many_attempts_throws_and_deletes() throws JsonProcessingException {
        OtpSession exhaustedSession = OtpSession.builder()
                .phoneNumber(PHONE).twilioSid("SID-001")
                .status(OtpStatus.PENDING).sentAt(Instant.now()).attemptCount(3)
                .build();

        when(valueOperations.get(KEY)).thenReturn("{}");
        when(objectMapper.readValue(anyString(), eq(OtpSession.class))).thenReturn(exhaustedSession);

        assertThrows(OtpException.class, () -> otpService.verifyOtp(PHONE, "123456"));
        verify(redis).delete(KEY);
    }

    @Test
    void verifyOtp_success_updates_session_to_verified() throws JsonProcessingException {
        OtpSession pendingSession = OtpSession.builder()
                .phoneNumber(PHONE).twilioSid("SID-001")
                .status(OtpStatus.PENDING).sentAt(Instant.now()).attemptCount(0)
                .build();

        when(valueOperations.get(KEY)).thenReturn("{}");
        when(objectMapper.readValue(anyString(), eq(OtpSession.class))).thenReturn(pendingSession);
        when(twilioVerifyService.verifyOtp(PHONE, "123456")).thenReturn(true);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"status\":\"VERIFIED\"}");

        boolean result = otpService.verifyOtp(PHONE, "123456");

        assertTrue(result);
        verify(valueOperations).set(eq(KEY), anyString(), eq(Duration.ofMinutes(2)));
    }

    @Test
    void verifyOtp_failure_increments_attempts() throws JsonProcessingException {
        OtpSession pendingSession = OtpSession.builder()
                .phoneNumber(PHONE).twilioSid("SID-001")
                .status(OtpStatus.PENDING).sentAt(Instant.now()).attemptCount(0)
                .build();

        when(valueOperations.get(KEY)).thenReturn("{}");
        when(objectMapper.readValue(anyString(), eq(OtpSession.class))).thenReturn(pendingSession);
        when(twilioVerifyService.verifyOtp(PHONE, "wrong")).thenReturn(false);
        when(redis.getExpire(KEY, TimeUnit.SECONDS)).thenReturn(240L);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        boolean result = otpService.verifyOtp(PHONE, "wrong");

        assertFalse(result);
        assertEquals(1, pendingSession.getAttemptCount());
        verify(valueOperations).set(eq(KEY), anyString(), eq(Duration.ofSeconds(240)));
    }

    @Test
    void invalidate_calls_redis_delete() {
        otpService.invalidate(PHONE);

        verify(redis).delete(KEY);
    }
}
