package com.pulsepay.user.controller;

import com.pulsepay.user.dto.request.*;
import com.pulsepay.user.dto.response.ApiResponse;
import com.pulsepay.user.dto.response.AuthResponse;
import com.pulsepay.user.dto.response.EmailOtpSentResponse;
import com.pulsepay.user.dto.response.EmailVerificationStatusResponse;
import com.pulsepay.user.dto.response.OtpSentResponse;
import com.pulsepay.user.dto.response.UserProfileResponse;
import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.constants.SecurityConstants;
import com.pulsepay.user.constants.UserApiPaths;
import com.pulsepay.user.service.AuthService;
import com.pulsepay.user.service.JwtService;
import com.pulsepay.user.service.UserService;
import com.pulsepay.user.exception.OtpException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;

/**
 * REST controller exposing user registration, authentication, OTP verification, and profile management APIs.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Tag(name = "User Auth", description = "User registration, OTP verification, login, profile management")
@RestController
@RequestMapping(UserApiPaths.BASE)
@RequiredArgsConstructor
public class UserAuthController {

	private final UserService userService;
	private final AuthService authService;
	private final JwtService jwtService;

	@Value("${otp.email-ttl-seconds:300}")
	private long emailOtpTtlSeconds;

	/** Registers a new user account and triggers phone OTP verification. */
	@PostMapping(UserApiPaths.REGISTER)
	@Operation(summary = "Register a new user")
	public ResponseEntity<ApiResponse<String>> register(@Valid @RequestBody RegisterRequest req) {
		userService.register(req);
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success(ApiMessages.REGISTRATION_SUCCESS));
	}

	/** Sends a one-time password to the specified phone number via SMS. */
	@PostMapping(UserApiPaths.SEND_OTP)
	@Operation(summary = "Send OTP to phone number")
	public ResponseEntity<ApiResponse<OtpSentResponse>> sendOtp(@Valid @RequestBody SendOtpRequest req) {
		OtpSentResponse resp = authService.sendOtp(req);
		return ResponseEntity.ok(ApiResponse.success(resp));
	}

	/** Sends an OTP to the user's registered email address. */
	@PostMapping(UserApiPaths.SEND_EMAIL_OTP)
	@Operation(summary = "Send OTP to registered email address")
	public ResponseEntity<ApiResponse<EmailOtpSentResponse>> sendEmailOtp(
			@Valid @RequestBody SendEmailOtpRequest req) {
		authService.sendEmailOtp(req);
		return ResponseEntity.ok(ApiResponse.success(EmailOtpSentResponse.builder()
				.message(ApiMessages.EMAIL_OTP_SENT_SUCCESS)
				.expiresIn(Math.toIntExact(emailOtpTtlSeconds))
				.build()));
	}

	/** Resends an email OTP subject to the configured resend cooldown. */
	@PostMapping(UserApiPaths.RESEND_EMAIL_OTP)
	@Operation(summary = "Resend OTP to registered email address")
	public ResponseEntity<ApiResponse<EmailOtpSentResponse>> resendEmailOtp(
			@Valid @RequestBody SendEmailOtpRequest req) {
		authService.resendEmailOtp(req);
		return ResponseEntity.ok(ApiResponse.success(EmailOtpSentResponse.builder()
				.message(ApiMessages.EMAIL_OTP_SENT_SUCCESS)
				.expiresIn(Math.toIntExact(emailOtpTtlSeconds))
				.build()));
	}

	/** Verifies the email OTP and marks the registered email address as verified. */
	@PostMapping(UserApiPaths.VERIFY_EMAIL_OTP)
	@Operation(summary = "Verify registered email address")
	public ResponseEntity<ApiResponse<String>> verifyEmailOtp(
			@Valid @RequestBody VerifyEmailOtpRequest req) {
		try {
			if (!authService.verifyEmailOtp(req)) {
				throw new OtpException(ApiMessages.INVALID_OTP);
			}
		} catch (OtpException ex) {
			throw new OtpException(ApiMessages.INVALID_OTP);
		}
		return ResponseEntity.ok(ApiResponse.success(ApiMessages.EMAIL_VERIFICATION_SUCCESS));
	}

	/** Returns the authenticated user's independent email verification status. */
	@GetMapping(UserApiPaths.EMAIL_VERIFICATION_STATUS)
	@Operation(summary = "Check email verification status",
			security = @SecurityRequirement(name = SecurityConstants.OPENAPI_BEARER_SCHEME))
	public ResponseEntity<ApiResponse<EmailVerificationStatusResponse>> getEmailVerificationStatus(
			@AuthenticationPrincipal UserDetails principal) {
		UserProfileResponse profile = userService.getProfile(principal.getUsername());
		return ResponseEntity.ok(ApiResponse.success(
				new EmailVerificationStatusResponse(profile.emailVerified())));
	}

	/** Verifies the submitted OTP code and issues JWT access and refresh tokens upon success. */
	@PostMapping(UserApiPaths.VERIFY_OTP)
	@Operation(summary = "Verify OTP and receive JWT tokens")
	public ResponseEntity<ApiResponse<AuthResponse>> verifyOtp(@Valid @RequestBody VerifyOtpRequest req) {
		AuthResponse resp = authService.verifyOtpAndLogin(req);
		return ResponseEntity.ok(ApiResponse.success(resp));
	}

	/** Authenticates a user with email and password and returns JWT tokens. */
	@PostMapping(UserApiPaths.LOGIN)
	@Operation(summary = "Login with email and password")
	public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest req) {
		AuthResponse resp = authService.login(req);
		return ResponseEntity.ok(ApiResponse.success(resp));
	}

	/** Issues a new access token and rotates the refresh token using a valid refresh token. */
	@PostMapping(UserApiPaths.REFRESH_TOKEN)
	@Operation(summary = "Refresh access token using refresh token")
	public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(@Valid @RequestBody RefreshTokenRequest req) {
		AuthResponse resp = authService.refreshToken(req);
		return ResponseEntity.ok(ApiResponse.success(resp));
	}

	/** Initiates the password reset flow by sending a reset link to the user's registered email. */
	@PostMapping(UserApiPaths.FORGOT_PASSWORD)
	@Operation(summary = "Request a password reset email")
	public ResponseEntity<ApiResponse<String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
		authService.forgotPassword(req);
		return ResponseEntity.ok(ApiResponse.success(ApiMessages.FORGOT_PASSWORD_SUCCESS));
	}

	/** Resets the user's password using a one-time reset token received via email. */
	@PostMapping(UserApiPaths.RESET_PASSWORD)
	@Operation(summary = "Reset password using token from email")
	public ResponseEntity<ApiResponse<String>> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
		authService.resetPassword(req);
		return ResponseEntity
				.ok(ApiResponse.success(ApiMessages.PASSWORD_RESET_SUCCESS));
	}

	/** Retrieves the profile details of the currently authenticated user. */
	@GetMapping(UserApiPaths.PROFILE)
	@Operation(summary = "Get authenticated user's profile",
			security = @SecurityRequirement(name = SecurityConstants.OPENAPI_BEARER_SCHEME))
	public ResponseEntity<ApiResponse<UserProfileResponse>> getProfile(@AuthenticationPrincipal UserDetails principal) {
		UserProfileResponse profile = userService.getProfile(principal.getUsername());
		return ResponseEntity.ok(ApiResponse.success(profile));
	}

	/** Changes the password of the currently authenticated user after verifying the current password. */
	@PostMapping(UserApiPaths.CHANGE_PASSWORD)
	@Operation(summary = "Change password for authenticated user",
			security = @SecurityRequirement(name = SecurityConstants.OPENAPI_BEARER_SCHEME))
	public ResponseEntity<ApiResponse<String>> changePassword(
			@AuthenticationPrincipal UserDetails principal,
			@Valid @RequestBody ChangePasswordRequest req) {
		userService.changePassword(principal.getUsername(), req);
		return ResponseEntity.ok(ApiResponse.success(ApiMessages.PASSWORD_CHANGED_SUCCESS));
	}

	/** Updates the first name and last name of the currently authenticated user. */
	@PutMapping(UserApiPaths.PROFILE)
	@Operation(summary = "Update authenticated user's profile",
			security = @SecurityRequirement(name = SecurityConstants.OPENAPI_BEARER_SCHEME))
	public ResponseEntity<ApiResponse<UserProfileResponse>> updateProfile(
			@AuthenticationPrincipal UserDetails principal, @Valid @RequestBody UpdateProfileRequest req) {
		UserProfileResponse updated = userService.updateProfile(principal.getUsername(), req);
		return ResponseEntity.ok(ApiResponse.success(updated));
	}

	/** Logs out the current session by blacklisting the access token and revoking the refresh token. */
	@PostMapping(UserApiPaths.LOGOUT)
	@Operation(summary = "Logout and invalidate tokens",
			security = @SecurityRequirement(name = SecurityConstants.OPENAPI_BEARER_SCHEME))
	public ResponseEntity<ApiResponse<String>> logout(@AuthenticationPrincipal UserDetails principal,
			@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
			@Valid @RequestBody(required = false) LogoutRequest req) {
		String jti = null;
		if (authHeader != null && authHeader.startsWith(SecurityConstants.BEARER_PREFIX)) {
			jti = jwtService.extractJti(authHeader.substring(SecurityConstants.BEARER_PREFIX.length()));
		}
		String userId = principal != null ? principal.getUsername() : null;
		authService.logout(req, jti, userId);
		return ResponseEntity.ok(ApiResponse.success(ApiMessages.LOGOUT_SUCCESS));
	}

	/** Logs out the user from all devices by revoking every refresh token and blacklisting the current access token. */
	@PostMapping(UserApiPaths.LOGOUT_ALL)
	@Operation(summary = "Logout from all devices and revoke all sessions",
			security = @SecurityRequirement(name = SecurityConstants.OPENAPI_BEARER_SCHEME))
	public ResponseEntity<ApiResponse<String>> logoutAll(@AuthenticationPrincipal UserDetails principal,
			@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
		String jti = null;
		if (authHeader != null && authHeader.startsWith(SecurityConstants.BEARER_PREFIX)) {
			jti = jwtService.extractJti(authHeader.substring(SecurityConstants.BEARER_PREFIX.length()));
		}
		authService.logoutAll(principal.getUsername(), jti);
		return ResponseEntity.ok(ApiResponse.success(ApiMessages.LOGOUT_ALL_SUCCESS));
	}
}
