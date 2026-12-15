package com.pulsepay.user.controller;

import com.pulsepay.user.dto.request.*;
import com.pulsepay.user.dto.response.ApiResponse;
import com.pulsepay.user.dto.response.AuthResponse;
import com.pulsepay.user.dto.response.OtpSentResponse;
import com.pulsepay.user.dto.response.UserProfileResponse;
import com.pulsepay.user.service.AuthService;
import com.pulsepay.user.service.JwtService;
import com.pulsepay.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller exposing user registration, authentication, OTP verification, and profile management APIs.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Tag(name = "User Auth", description = "User registration, OTP verification, login, profile management")
@RestController
@RequestMapping("/api/v1/user")
@RequiredArgsConstructor
public class UserAuthController {

	private final UserService userService;
	private final AuthService authService;
	private final JwtService jwtService;

	/** Registers a new user account and triggers phone OTP verification. */
	@PostMapping("/register")
	@Operation(summary = "Register a new user")
	public ResponseEntity<ApiResponse<String>> register(@Valid @RequestBody RegisterRequest req) {
		userService.register(req);
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("Registration successful. Please verify your phone number with OTP."));
	}

	/** Sends a one-time password to the specified phone number via SMS. */
	@PostMapping("/send-otp")
	@Operation(summary = "Send OTP to phone number")
	public ResponseEntity<ApiResponse<OtpSentResponse>> sendOtp(@Valid @RequestBody SendOtpRequest req) {
		OtpSentResponse resp = authService.sendOtp(req);
		return ResponseEntity.ok(ApiResponse.success(resp));
	}

	/** Verifies the submitted OTP code and issues JWT access and refresh tokens upon success. */
	@PostMapping("/verify-otp")
	@Operation(summary = "Verify OTP and receive JWT tokens")
	public ResponseEntity<ApiResponse<AuthResponse>> verifyOtp(@Valid @RequestBody VerifyOtpRequest req) {
		AuthResponse resp = authService.verifyOtpAndLogin(req);
		return ResponseEntity.ok(ApiResponse.success(resp));
	}

	/** Authenticates a user with email and password and returns JWT tokens. */
	@PostMapping("/login")
	@Operation(summary = "Login with email and password")
	public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest req) {
		AuthResponse resp = authService.login(req);
		return ResponseEntity.ok(ApiResponse.success(resp));
	}

	/** Issues a new access token and rotates the refresh token using a valid refresh token. */
	@PostMapping("/refresh-token")
	@Operation(summary = "Refresh access token using refresh token")
	public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(@Valid @RequestBody RefreshTokenRequest req) {
		AuthResponse resp = authService.refreshToken(req);
		return ResponseEntity.ok(ApiResponse.success(resp));
	}

	/** Initiates the password reset flow by sending a reset link to the user's registered email. */
	@PostMapping("/forgot-password")
	@Operation(summary = "Request a password reset email")
	public ResponseEntity<ApiResponse<String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
		authService.forgotPassword(req);
		return ResponseEntity.ok(ApiResponse.success("If that email exists, a reset link has been sent."));
	}

	/** Resets the user's password using a one-time reset token received via email. */
	@PostMapping("/reset-password")
	@Operation(summary = "Reset password using token from email")
	public ResponseEntity<ApiResponse<String>> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
		authService.resetPassword(req);
		return ResponseEntity
				.ok(ApiResponse.success("Password reset successfully. Please login with your new password."));
	}

	/** Retrieves the profile details of the currently authenticated user. */
	@GetMapping("/profile")
	@Operation(summary = "Get authenticated user's profile", security = @SecurityRequirement(name = "bearerAuth"))
	public ResponseEntity<ApiResponse<UserProfileResponse>> getProfile(@AuthenticationPrincipal UserDetails principal) {
		UserProfileResponse profile = userService.getProfile(principal.getUsername());
		return ResponseEntity.ok(ApiResponse.success(profile));
	}

	/** Changes the password of the currently authenticated user after verifying the current password. */
	@PostMapping("/change-password")
	@Operation(summary = "Change password for authenticated user", security = @SecurityRequirement(name = "bearerAuth"))
	public ResponseEntity<ApiResponse<String>> changePassword(
			@AuthenticationPrincipal UserDetails principal,
			@Valid @RequestBody ChangePasswordRequest req) {
		userService.changePassword(principal.getUsername(), req);
		return ResponseEntity.ok(ApiResponse.success("Password changed successfully"));
	}

	/** Updates the first name and last name of the currently authenticated user. */
	@PutMapping("/profile")
	@Operation(summary = "Update authenticated user's profile", security = @SecurityRequirement(name = "bearerAuth"))
	public ResponseEntity<ApiResponse<UserProfileResponse>> updateProfile(
			@AuthenticationPrincipal UserDetails principal, @Valid @RequestBody UpdateProfileRequest req) {
		UserProfileResponse updated = userService.updateProfile(principal.getUsername(), req);
		return ResponseEntity.ok(ApiResponse.success(updated));
	}

	/** Logs out the current session by blacklisting the access token and revoking the refresh token. */
	@PostMapping("/logout")
	@Operation(summary = "Logout and invalidate tokens", security = @SecurityRequirement(name = "bearerAuth"))
	public ResponseEntity<ApiResponse<String>> logout(@AuthenticationPrincipal UserDetails principal,
			@RequestHeader(value = "Authorization", required = false) String authHeader,
			@Valid @RequestBody(required = false) LogoutRequest req) {
		String jti = null;
		if (authHeader != null && authHeader.startsWith("Bearer ")) {
			jti = jwtService.extractJti(authHeader.substring(7));
		}
		String email = principal != null ? principal.getUsername() : null;
		authService.logout(req, jti, email);
		return ResponseEntity.ok(ApiResponse.success("Logged out successfully"));
	}

	/** Logs out the user from all devices by revoking every refresh token and blacklisting the current access token. */
	@PostMapping("/logout-all")
	@Operation(summary = "Logout from all devices and revoke all sessions",
			security = @SecurityRequirement(name = "bearerAuth"))
	public ResponseEntity<ApiResponse<String>> logoutAll(@AuthenticationPrincipal UserDetails principal,
			@RequestHeader(value = "Authorization", required = false) String authHeader) {
		String jti = null;
		if (authHeader != null && authHeader.startsWith("Bearer ")) {
			jti = jwtService.extractJti(authHeader.substring(7));
		}
		authService.logoutAll(principal.getUsername(), jti);
		return ResponseEntity.ok(ApiResponse.success("Logged out from all devices successfully"));
	}
}
