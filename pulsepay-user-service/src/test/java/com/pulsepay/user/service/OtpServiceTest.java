package com.pulsepay.user.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.enums.OtpStatus;
import com.pulsepay.user.exception.OtpException;
import com.pulsepay.user.exception.RateLimitException;
import com.pulsepay.user.exception.UserNotFoundException;
import com.pulsepay.user.model.OtpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

	private static final String PHONE = "+1234567890";
	private static final String KEY = "otp:session:" + PHONE;
	private static final String EMAIL = "ava@example.com";
	private static final String USER_ID = "user-123";
	private static final String EMAIL_KEY = "otp:email:session:" + USER_ID;
	private static final String EMAIL_COOLDOWN_KEY = "otp:rate-limit:" + EMAIL_KEY;
	private static final Pattern OTP_PATTERN = Pattern.compile("Dear [^,]+, (\\d{6}) is your OTP");

	@Mock
	private TwilioSmsService twilioSmsService;

	@Mock
	private EmailOtpDeliveryService emailOtpDeliveryService;

	@Mock
	private StringRedisTemplate redis;

	@Mock
	private ValueOperations<String, String> valueOperations;

	@Mock
	private UserService userService;

	private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
	private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
	private OtpService otpService;

	@BeforeEach
	void setUp() {
		lenient().when(redis.opsForValue()).thenReturn(valueOperations);
		lenient().when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class)))
				.thenReturn(true);
		lenient().when(valueOperations.increment(anyString())).thenReturn(1L);
		otpService = new OtpService(redis, objectMapper, passwordEncoder, userService,
				twilioSmsService, emailOtpDeliveryService);
		ReflectionTestUtils.setField(otpService, "otpTtlSeconds", 300L);
		ReflectionTestUtils.setField(otpService, "verifiedSessionTtlSeconds", 120L);
		ReflectionTestUtils.setField(otpService, "rateLimitWindow", 60L);
		ReflectionTestUtils.setField(otpService, "maxAttempts", 3);
		ReflectionTestUtils.setField(otpService, "emailOtpTtlSeconds", 300L);
	}

	@Test
	void sendOtp_formatsSmsAndStoresOnlyHashedOtpForExactlyFiveMinutes() throws Exception {
		when(userService.findByPhoneNumber(PHONE)).thenReturn(User.builder().firstName("Ava").build());
		ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
		doNothing().when(twilioSmsService).sendOtp(eq(PHONE), messageCaptor.capture());

		otpService.sendOtp(PHONE);

		Matcher matcher = OTP_PATTERN.matcher(messageCaptor.getValue());
		assertTrue(matcher.find());
		String sentOtp = matcher.group(1);
		assertTrue(messageCaptor.getValue().startsWith("Dear Ava, "));
		assertTrue(messageCaptor.getValue().contains("Valid for 5 minutes."));

		ArgumentCaptor<String> sessionCaptor = ArgumentCaptor.forClass(String.class);
		verify(valueOperations).set(eq(KEY), sessionCaptor.capture(), eq(Duration.ofMinutes(5)));
		OtpSession session = objectMapper.readValue(sessionCaptor.getValue(), OtpSession.class);
		assertNotEquals(sentOtp, session.getOtpHash());
		assertTrue(passwordEncoder.matches(sentOtp, session.getOtpHash()));
	}

	@Test
	void sendOtp_usesCustomerWhenUserIsUnavailable() throws Exception {
		when(userService.findByPhoneNumber(PHONE)).thenThrow(new UserNotFoundException("not found"));
		ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
		doNothing().when(twilioSmsService).sendOtp(eq(PHONE), messageCaptor.capture());

		otpService.sendOtp(PHONE);

		assertTrue(messageCaptor.getValue().startsWith("Dear Customer, "));
		verify(valueOperations).set(eq(KEY), anyString(), eq(Duration.ofMinutes(5)));
	}

	@Test
	void sendOtp_pendingSessionWithinRateLimitThrows() throws Exception {
		when(valueOperations.setIfAbsent(
				eq("otp:rate-limit:" + KEY), anyString(), any(Duration.class))).thenReturn(false);
		when(redis.getExpire("otp:rate-limit:" + KEY, TimeUnit.SECONDS)).thenReturn(50L);

		assertThrows(RateLimitException.class, () -> otpService.sendOtp(PHONE));
		verifyNoInteractions(twilioSmsService);
	}

	@Test
	void verifyOtp_successMarksSessionVerifiedWithoutCallingTwilio() throws Exception {
		OtpSession pendingSession = session(OtpStatus.PENDING, 0, passwordEncoder.encode("123456"));
		when(valueOperations.get(KEY)).thenReturn(objectMapper.writeValueAsString(pendingSession));

		assertTrue(otpService.verifyOtp(PHONE, "123456"));

		ArgumentCaptor<String> sessionCaptor = ArgumentCaptor.forClass(String.class);
		verify(valueOperations).set(eq(KEY), sessionCaptor.capture(), eq(Duration.ofMinutes(2)));
		assertEquals(OtpStatus.VERIFIED, objectMapper.readValue(sessionCaptor.getValue(), OtpSession.class).getStatus());
		verifyNoInteractions(twilioSmsService);
	}

	@Test
	void verifyOtp_invalidCodeIncrementsAttemptsAndPreservesRemainingLifetime() throws Exception {
		OtpSession pendingSession = session(OtpStatus.PENDING, 0, passwordEncoder.encode("123456"));
		when(valueOperations.get(KEY)).thenReturn(objectMapper.writeValueAsString(pendingSession));
		when(redis.getExpire(KEY, TimeUnit.MILLISECONDS)).thenReturn(240_000L);
		when(valueOperations.increment("otp:attempts:" + KEY)).thenReturn(1L);

		assertFalse(otpService.verifyOtp(PHONE, "654321"));

		ArgumentCaptor<String> sessionCaptor = ArgumentCaptor.forClass(String.class);
		verify(valueOperations).set(eq(KEY), sessionCaptor.capture(), eq(Duration.ofMillis(240_000L)));
		assertEquals(1, objectMapper.readValue(sessionCaptor.getValue(), OtpSession.class).getAttemptCount());
		verifyNoInteractions(twilioSmsService);
	}

	@Test
	void verifyOtp_missingSessionThrows() {
		when(valueOperations.get(KEY)).thenReturn(null);

		assertThrows(OtpException.class, () -> otpService.verifyOtp(PHONE, "123456"));
	}

	@Test
	void verifyOtp_nonPendingSessionThrows() throws Exception {
		OtpSession verifiedSession = session(OtpStatus.VERIFIED, 0, passwordEncoder.encode("123456"));
		when(valueOperations.get(KEY)).thenReturn(objectMapper.writeValueAsString(verifiedSession));

		assertThrows(OtpException.class, () -> otpService.verifyOtp(PHONE, "123456"));
	}

	@Test
	void verifyOtp_tooManyAttemptsDeletesSessionAndThrows() throws Exception {
		OtpSession exhaustedSession = session(OtpStatus.PENDING, 3, passwordEncoder.encode("123456"));
		when(valueOperations.get(KEY)).thenReturn(objectMapper.writeValueAsString(exhaustedSession));

		assertThrows(OtpException.class, () -> otpService.verifyOtp(PHONE, "123456"));
		verify(redis).delete(KEY);
	}

	@Test
	void invalidateDeletesSession() {
		otpService.invalidate(PHONE);

		verify(redis).delete(KEY);
	}

	@Test
	void sendEmailOtp_sendsSixDigitCodeAndStoresOnlyHashForFiveMinutes() throws Exception {
		User user = emailUser(false);
		when(userService.findByEmail(EMAIL)).thenReturn(user);
		when(valueOperations.get(EMAIL_KEY)).thenReturn(null);
		ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);

		otpService.sendEmailOtp(EMAIL);

		verify(emailOtpDeliveryService).sendOtp(eq(EMAIL), eq("Ava Morgan"), otpCaptor.capture(), eq(5));
		assertTrue(otpCaptor.getValue().matches("\\d{6}"));
		ArgumentCaptor<String> sessionCaptor = ArgumentCaptor.forClass(String.class);
		verify(valueOperations).set(eq(EMAIL_KEY), sessionCaptor.capture(), eq(Duration.ofMinutes(5)));
		OtpSession session = objectMapper.readValue(sessionCaptor.getValue(), OtpSession.class);
		assertEquals(USER_ID, session.getUserId());
		assertEquals(EMAIL, session.getEmailAddress());
		assertNotEquals(otpCaptor.getValue(), session.getOtpHash());
		assertTrue(passwordEncoder.matches(otpCaptor.getValue(), session.getOtpHash()));
		verify(valueOperations, never()).set(eq(KEY), anyString(), any(Duration.class));
	}

	@Test
	void sendEmailOtp_pendingSessionWithinCooldownRejectsResend() throws Exception {
		OtpSession pending = emailSession(OtpStatus.PENDING, 0, passwordEncoder.encode("123456"));
		String json = objectMapper.writeValueAsString(pending);
		when(userService.findByEmail(EMAIL)).thenReturn(emailUser(false));
		when(valueOperations.get(EMAIL_KEY)).thenReturn(json);
		when(valueOperations.setIfAbsent(
				eq(EMAIL_COOLDOWN_KEY), anyString(), any(Duration.class))).thenReturn(false);
		when(redis.getExpire(EMAIL_COOLDOWN_KEY, TimeUnit.SECONDS)).thenReturn(50L);

		assertDoesNotThrow(() -> otpService.resendEmailOtp(EMAIL));
		verifyNoInteractions(emailOtpDeliveryService);
	}

	@Test
	void verifyEmailOtp_successMarksOnlyEmailVerifiedAndConsumesSession() throws Exception {
		OtpSession pending = emailSession(OtpStatus.PENDING, 0, passwordEncoder.encode("123456"));
		when(userService.findByEmail(EMAIL)).thenReturn(emailUser(false));
		when(valueOperations.get(EMAIL_KEY)).thenReturn(objectMapper.writeValueAsString(pending));

		assertTrue(otpService.verifyEmailOtp(EMAIL, "123456"));

		verify(userService).markEmailVerified(USER_ID, EMAIL);
		verify(redis).delete(EMAIL_KEY);
		verify(redis, never()).delete(KEY);
		verifyNoInteractions(twilioSmsService, emailOtpDeliveryService);
	}

	@Test
	void verifyEmailOtp_wrongCodeTracksAttemptAndKeepsExpiry() throws Exception {
		OtpSession pending = emailSession(OtpStatus.PENDING, 0, passwordEncoder.encode("123456"));
		when(userService.findByEmail(EMAIL)).thenReturn(emailUser(false));
		when(valueOperations.get(EMAIL_KEY)).thenReturn(objectMapper.writeValueAsString(pending));
		when(redis.getExpire(EMAIL_KEY, TimeUnit.MILLISECONDS)).thenReturn(240_000L);
		when(valueOperations.increment("otp:attempts:" + EMAIL_KEY)).thenReturn(1L);

		assertFalse(otpService.verifyEmailOtp(EMAIL, "654321"));

		ArgumentCaptor<String> sessionCaptor = ArgumentCaptor.forClass(String.class);
		verify(valueOperations).set(eq(EMAIL_KEY), sessionCaptor.capture(), eq(Duration.ofMillis(240_000L)));
		assertEquals(1, objectMapper.readValue(sessionCaptor.getValue(), OtpSession.class).getAttemptCount());
		verify(userService, never()).markEmailVerified(anyString(), anyString());
	}

	@Test
	void verifyEmailOtp_attemptLimitDeletesSessionAndRejectsFurtherAttempts() throws Exception {
		OtpSession exhausted = emailSession(OtpStatus.PENDING, 3, passwordEncoder.encode("123456"));
		when(userService.findByEmail(EMAIL)).thenReturn(emailUser(false));
		when(valueOperations.get(EMAIL_KEY)).thenReturn(objectMapper.writeValueAsString(exhausted));

		assertThrows(OtpException.class, () -> otpService.verifyEmailOtp(EMAIL, "123456"));

		verify(redis).delete(EMAIL_KEY);
		verify(userService, never()).markEmailVerified(anyString(), anyString());
	}

	@Test
	void verifyEmailOtp_expiredSessionIsRejected() {
		when(userService.findByEmail(EMAIL)).thenReturn(emailUser(false));
		when(valueOperations.get(EMAIL_KEY)).thenReturn(null);

		assertThrows(OtpException.class, () -> otpService.verifyEmailOtp(EMAIL, "123456"));
		verify(userService, never()).markEmailVerified(anyString(), anyString());
	}

	@Test
	void verifyEmailOtp_emailChangedAfterSendInvalidatesSession() throws Exception {
		OtpSession pending = emailSession(OtpStatus.PENDING, 0, passwordEncoder.encode("123456"));
		User changedEmail = emailUser(false);
		changedEmail.setEmail("new@example.com");
		when(userService.findByEmail("new@example.com")).thenReturn(changedEmail);
		when(valueOperations.get(EMAIL_KEY)).thenReturn(objectMapper.writeValueAsString(pending));

		assertThrows(OtpException.class, () -> otpService.verifyEmailOtp("new@example.com", "123456"));

		verify(redis).delete(EMAIL_KEY);
		verify(userService, never()).markEmailVerified(anyString(), anyString());
	}

	@Test
	void sendEmailOtp_alreadyVerifiedEmailDoesNotRevealAccountStatus() {
		when(userService.findByEmail(EMAIL)).thenReturn(emailUser(true));

		assertDoesNotThrow(() -> otpService.sendEmailOtp(EMAIL));

		verifyNoInteractions(emailOtpDeliveryService);
	}

	@Test
	void sendEmailOtp_unknownAddressReturnsWithoutRevealingAccountExistence() {
		when(userService.findByEmail(EMAIL)).thenThrow(new UserNotFoundException("not found"));

		assertDoesNotThrow(() -> otpService.sendEmailOtp(EMAIL));

		verifyNoInteractions(emailOtpDeliveryService);
		verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
	}

	@Test
	void verifyEmailOtp_unknownAddressReturnsGenericInvalidResult() {
		when(userService.findByEmail(EMAIL)).thenThrow(new UserNotFoundException("not found"));

		assertFalse(otpService.verifyEmailOtp(EMAIL, "123456"));
	}

	private OtpSession session(OtpStatus status, int attempts, String otpHash) {
		return OtpSession.builder()
				.phoneNumber(PHONE)
				.otpHash(otpHash)
				.status(status)
				.sentAt(Instant.now())
				.attemptCount(attempts)
				.build();
	}

	private User emailUser(boolean emailVerified) {
		return User.builder()
				.id(USER_ID)
				.firstName("Ava")
				.lastName("Morgan")
				.email(EMAIL)
				.emailVerified(emailVerified)
				.phoneVerified(false)
				.build();
	}

	private OtpSession emailSession(OtpStatus status, int attempts, String otpHash) {
		return OtpSession.builder()
				.userId(USER_ID)
				.emailAddress(EMAIL)
				.otpHash(otpHash)
				.status(status)
				.sentAt(Instant.now())
				.attemptCount(attempts)
				.build();
	}
}
