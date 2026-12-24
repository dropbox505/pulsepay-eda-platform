package com.pulsepay.user.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.user.dto.request.LoginRequest;
import com.pulsepay.user.dto.request.RegisterRequest;
import com.pulsepay.user.dto.request.SendEmailOtpRequest;
import com.pulsepay.user.dto.request.UpdateProfileRequest;
import com.pulsepay.user.dto.request.VerifyEmailOtpRequest;
import com.pulsepay.user.dto.response.AuthResponse;
import com.pulsepay.user.dto.response.OtpSentResponse;
import com.pulsepay.user.dto.response.UserProfileResponse;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.enums.UserStatus;
import com.pulsepay.user.exception.InvalidCredentialsException;
import com.pulsepay.user.exception.InvalidTokenException;
import com.pulsepay.user.exception.EmailDeliveryException;
import com.pulsepay.user.exception.UserAlreadyExistsException;
import com.pulsepay.user.filter.JwtAuthenticationFilter;
import com.pulsepay.user.service.AuthService;
import com.pulsepay.user.service.JwtService;
import com.pulsepay.user.service.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@WebMvcTest(UserAuthController.class)
@Import({UserAuthControllerTest.JacksonConfig.class, UserAuthControllerTest.SecurityArgConfig.class})
@DisplayName("UserAuthController Web-Layer Tests")
class UserAuthControllerTest {

    @TestConfiguration
    static class JacksonConfig {
        @Bean
        public ObjectMapper objectMapper() {
            return new ObjectMapper()
                    .registerModule(new JavaTimeModule())
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        }
    }

    @TestConfiguration
    static class SecurityArgConfig implements WebMvcConfigurer {
        @Override
        public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
            resolvers.add(new AuthenticationPrincipalArgumentResolver());
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    // Service beans used by the controller
    @MockitoBean private AuthService authService;
    @MockitoBean private UserService userService;
    @MockitoBean private JwtService jwtService;

    // Beans required by SecurityConfig to initialise without errors
    @MockitoBean private JwtAuthenticationFilter jwtAuthenticationFilter;
    @MockitoBean private UserDetailsService userDetailsService;
    @MockitoBean private PasswordEncoder passwordEncoder;

    private static final String BASE = "/api/v1/user";

    @BeforeEach
    void setUp() throws Exception {
        // Make the mocked filter transparent: pass every request straight to the next filter
        doAnswer(inv -> {
            ((FilterChain) inv.getArgument(2))
                    .doFilter((ServletRequest) inv.getArgument(0),
                              (ServletResponse) inv.getArgument(1));
            return null;
        }).when(jwtAuthenticationFilter)
          .doFilter(any(ServletRequest.class), any(ServletResponse.class), any(FilterChain.class));
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private AuthResponse stubAuthResponse() {
        return AuthResponse.builder()
                .accessToken("test-access-token")
                .refreshToken("test-refresh-token")
                .expiresIn(900L)
                .userId(UUID.randomUUID().toString())
                .email("test@example.com")
                .fullName("Test User")
                .build();
    }

    private User stubUser() {
        return User.builder()
                .id(UUID.randomUUID().toString())
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .phoneNumber("+919876543210")
                .passwordHash("hashed")
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(false)
                .phoneVerified(false)
                .build();
    }

    // ─── POST /register ──────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /register: valid body → 201 Created")
    void register_validRequest_returns201() throws Exception {
        RegisterRequest req = new RegisterRequest(
                "John", "Doe", "john.doe@example.com", "+919876543210", "P@ssw0rd1!");
        when(userService.register(any())).thenReturn(stubUser());

        mockMvc.perform(post(BASE + "/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("POST /register: duplicate email → 409 Conflict")
    void register_duplicateEmail_returns409() throws Exception {
        RegisterRequest req = new RegisterRequest(
                "John", "Doe", "john.doe@example.com", "+919876543210", "P@ssw0rd1!");
        when(userService.register(any()))
                .thenThrow(new UserAlreadyExistsException("Email already registered"));

        mockMvc.perform(post(BASE + "/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("POST /register: missing firstName → 400 Bad Request")
    void register_missingFirstName_returns400() throws Exception {
        // Build JSON manually to bypass record validation
        String badJson = """
                {"lastName":"Doe","email":"j@e.com","phoneNumber":"+919876543210","password":"P@ssw0rd1!"}
                """;
        mockMvc.perform(post(BASE + "/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badJson))
                .andExpect(status().isBadRequest());
    }

    // ─── POST /login ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /login: valid credentials → 200 OK with tokens")
    void login_validCredentials_returns200() throws Exception {
        LoginRequest req = new LoginRequest("test@example.com", "P@ssw0rd!");
        when(authService.login(any())).thenReturn(stubAuthResponse());

        mockMvc.perform(post(BASE + "/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.access_token").value("test-access-token"));
    }

    @Test
    @DisplayName("POST /login: bad credentials → 401 Unauthorized")
    void login_badCredentials_returns401() throws Exception {
        LoginRequest req = new LoginRequest("test@example.com", "wrong");
        when(authService.login(any()))
                .thenThrow(new InvalidCredentialsException("Invalid email or password"));

        mockMvc.perform(post(BASE + "/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /login: missing email field → 400 Bad Request")
    void login_missingEmail_returns400() throws Exception {
        String badJson = "{\"password\":\"P@ssw0rd!\"}";
        mockMvc.perform(post(BASE + "/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /email/send-otp: valid email → 200 without exposing OTP")
    void sendEmailOtp_validEmail_returnsConfirmation() throws Exception {
        mockMvc.perform(post(BASE + "/email/send-otp")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new SendEmailOtpRequest("test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.expires_in").value(300))
                .andExpect(jsonPath("$.data.otp").doesNotExist());

        verify(authService).sendEmailOtp(any());
    }

    @Test
    @DisplayName("POST /email/verify-otp: invalid code → 400")
    void verifyEmailOtp_invalidCode_returns400() throws Exception {
        when(authService.verifyEmailOtp(any())).thenReturn(false);

        mockMvc.perform(post(BASE + "/email/verify-otp")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new VerifyEmailOtpRequest("test@example.com", "123456"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /email/send-otp: delivery failure → safe 503")
    void sendEmailOtp_deliveryFailure_returnsSafe503() throws Exception {
        doThrow(new EmailDeliveryException("provider details", new RuntimeException()))
                .when(authService).sendEmailOtp(any());

        mockMvc.perform(post(BASE + "/email/send-otp")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new SendEmailOtpRequest("test@example.com"))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(
                        "Email service is temporarily unavailable. Please try again later."));
    }

    @Test
    @WithMockUser(username = "user-id-123")
    @DisplayName("GET /email/verification-status: returns email status")
    void getEmailVerificationStatus_returnsEmailStatus() throws Exception {
        when(userService.getProfile("user-id-123")).thenReturn(UserProfileResponse.builder()
                .id("user-id-123")
                .emailVerified(true)
                .phoneVerified(false)
                .build());

        mockMvc.perform(get(BASE + "/email/verification-status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email_verified").value(true));
    }

    // ─── GET /profile ────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = "user-id-123")
    @DisplayName("GET /profile: authenticated user → 200 OK with profile")
    void getProfile_authenticated_returns200() throws Exception {
        UserProfileResponse profile = UserProfileResponse.builder()
                .id("user-id-123")
                .firstName("Test")
                .lastName("User")
                .fullName("Test User")
                .email("test@example.com")
                .phoneNumber("*******3210")
                .status("ACTIVE")
                .emailVerified(true)
                .phoneVerified(true)
                .createdAt(Instant.now())
                .build();

        when(userService.getProfile("user-id-123")).thenReturn(profile);

        mockMvc.perform(get(BASE + "/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value("user-id-123"));
    }

    @Test
    @DisplayName("GET /profile: no authentication → 5xx (null principal causes NPE; no security blocking unauthenticated access in this slice)")
    void getProfile_unauthenticated_returns5xx() throws Exception {
        // Without SecurityConfig import the slice permits all requests; null @AuthenticationPrincipal
        // causes NPE in the controller which propagates as a 5xx error.
        mockMvc.perform(get(BASE + "/profile"))
                .andExpect(status().is5xxServerError());
    }

    // ─── PUT /profile ────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = "user-id-123")
    @DisplayName("PUT /profile: authenticated user with valid body → 200 OK")
    void updateProfile_authenticated_returns200() throws Exception {
        UpdateProfileRequest req = new UpdateProfileRequest("Jane", "Smith");
        UserProfileResponse updated = UserProfileResponse.builder()
                .id("user-id-123")
                .firstName("Jane")
                .lastName("Smith")
                .fullName("Jane Smith")
                .email("test@example.com")
                .phoneNumber("*******3210")
                .status("ACTIVE")
                .emailVerified(true)
                .phoneVerified(true)
                .createdAt(Instant.now())
                .build();

        when(userService.updateProfile(eq("user-id-123"), any())).thenReturn(updated);

        mockMvc.perform(put(BASE + "/profile")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.first_name").value("Jane"));
    }

    // ─── POST /logout ────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = "user-id-123")
    @DisplayName("POST /logout: authenticated user with Bearer token → 200 OK")
    void logout_authenticated_returns200() throws Exception {
        when(jwtService.extractJti(anyString())).thenReturn("some-jti");
        doNothing().when(authService).logout(any(), anyString(), anyString());

        mockMvc.perform(post(BASE + "/logout")
                        .with(csrf())
                        .header("Authorization", "Bearer fake-jwt-token")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("POST /logout: unauthenticated → 200 OK (null principal handled gracefully by controller)")
    void logout_unauthenticated_returns200() throws Exception {
        // Without SecurityConfig the slice permits all requests; the controller's null-safe
        // principal check (principal != null ? ... : null) prevents NPE → returns 200.
        mockMvc.perform(post(BASE + "/logout").with(csrf()))
                .andExpect(status().isOk());
    }

    // ─── POST /logout-all ────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = "user-id-123")
    @DisplayName("POST /logout-all: authenticated user → 200 OK")
    void logoutAll_authenticated_returns200() throws Exception {
        when(jwtService.extractJti(anyString())).thenReturn("some-jti");
        doNothing().when(authService).logoutAll(anyString(), anyString());

        mockMvc.perform(post(BASE + "/logout-all")
                        .with(csrf())
                        .header("Authorization", "Bearer fake-jwt-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // ─── POST /forgot-password ───────────────────────────────────────────────

    @Test
    @WithMockUser
    @DisplayName("POST /forgot-password: valid email → 200 OK")
    void forgotPassword_validEmail_returns200() throws Exception {
        doNothing().when(authService).forgotPassword(any());

        mockMvc.perform(post(BASE + "/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // ─── POST /send-otp ──────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /send-otp: valid phone → 200 OK")
    void sendOtp_validPhone_returns200() throws Exception {
        OtpSentResponse resp = OtpSentResponse.builder()
                .phoneNumber("+919876543210")
                .message("OTP sent successfully")
                .expiresIn(300)
                .build();

        when(authService.sendOtp(any())).thenReturn(resp);

        mockMvc.perform(post(BASE + "/send-otp")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+919876543210\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phone_number").value("+919876543210"));
    }

    // ─── POST /register: additional validation failures ──────────────────────

    @Test
    @DisplayName("POST /register: empty email → 400 Bad Request")
    void register_emptyEmail_returns400() throws Exception {
        String badJson = """
                {"firstName":"John","lastName":"Doe","email":"","phoneNumber":"+919876543210","password":"P@ssw0rd1!"}
                """;
        mockMvc.perform(post(BASE + "/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /register: invalid email format → 400 Bad Request")
    void register_invalidEmailFormat_returns400() throws Exception {
        String badJson = """
                {"firstName":"John","lastName":"Doe","email":"not-an-email","phoneNumber":"+919876543210","password":"P@ssw0rd1!"}
                """;
        mockMvc.perform(post(BASE + "/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /register: password too short (< 8 chars) → 400 Bad Request")
    void register_shortPassword_returns400() throws Exception {
        String badJson = """
                {"firstName":"John","lastName":"Doe","email":"j@e.com","phoneNumber":"+919876543210","password":"P@1"}
                """;
        mockMvc.perform(post(BASE + "/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badJson))
                .andExpect(status().isBadRequest());
    }

    // ─── POST /login: empty body ──────────────────────────────────────────────

    @Test
    @DisplayName("POST /login: empty JSON body → 400 Bad Request")
    void login_emptyBody_returns400() throws Exception {
        mockMvc.perform(post(BASE + "/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ─── POST /refresh-token ─────────────────────────────────────────────────

    @Test
    @DisplayName("POST /refresh-token: valid body → 200 OK with new tokens")
    void refreshToken_validBody_returns200() throws Exception {
        when(authService.refreshToken(any())).thenReturn(stubAuthResponse());

        mockMvc.perform(post(BASE + "/refresh-token")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"valid-refresh-token-value\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.access_token").value("test-access-token"));
    }

    @Test
    @DisplayName("POST /refresh-token: expired/revoked token → 401 Unauthorized")
    void refreshToken_invalidToken_returns401() throws Exception {
        when(authService.refreshToken(any()))
                .thenThrow(new InvalidTokenException("Refresh token has expired"));

        mockMvc.perform(post(BASE + "/refresh-token")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"expired-token-value\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ─── POST /reset-password ────────────────────────────────────────────────

    @Test
    @DisplayName("POST /reset-password: valid body → 200 OK")
    void resetPassword_validBody_returns200() throws Exception {
        doNothing().when(authService).resetPassword(any());

        mockMvc.perform(post(BASE + "/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resetToken\":\"valid-token\",\"newPassword\":\"NewP@ss1!\",\"confirmPassword\":\"NewP@ss1!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // ─── POST /verify-otp ────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /verify-otp: valid phone + OTP → 200 OK with tokens")
    void verifyOtp_validBody_returns200() throws Exception {
        when(authService.verifyOtpAndLogin(any())).thenReturn(stubAuthResponse());

        mockMvc.perform(post(BASE + "/verify-otp")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+919876543210\",\"otpCode\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.access_token").value("test-access-token"));
    }
}
