package com.pulsepay.user.security;

import com.pulsepay.user.controller.UserAuthController;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import org.springframework.context.annotation.Import;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies that the SecurityConfig permit/deny rules are applied correctly.
 *
 * <p>Public endpoints must be accessible without a JWT (not 401).
 * Protected endpoints must reject unauthenticated requests with 401.
 *
 * <p>Uses {@code @WebMvcTest} to load only the web layer (controller + security),
 * with all service dependencies replaced by mocks.
 */
@WebMvcTest(UserAuthController.class)
@Import(com.pulsepay.user.config.SecurityConfig.class)
@DisplayName("SecurityConfig Access-Control Tests")
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    // ── Service deps (controller) ────────────────────────────────────────────
    @MockitoBean private AuthService authService;
    @MockitoBean private UserService userService;
    @MockitoBean private JwtService jwtService;

    // ── Security-wiring deps (SecurityConfig) ───────────────────────────────
    @MockitoBean private JwtAuthenticationFilter jwtAuthenticationFilter;
    @MockitoBean private UserDetailsService userDetailsService;
    @MockitoBean private PasswordEncoder passwordEncoder;

    @BeforeEach
    void passFilterThrough() throws Exception {
        // Make the mocked filter transparent so request processing continues normally
        doAnswer(inv -> {
            ((FilterChain) inv.getArgument(2))
                    .doFilter((ServletRequest) inv.getArgument(0),
                              (ServletResponse) inv.getArgument(1));
            return null;
        }).when(jwtAuthenticationFilter)
          .doFilter(any(ServletRequest.class), any(ServletResponse.class), any(FilterChain.class));
    }

    // ─── Public endpoints – must NOT return 401 ────────────────────────────
    // Submitting an empty JSON body causes 400 validation failure – that proves
    // Spring Security let the request through (401 would mean security blocked it).

    @Test
    @DisplayName("POST /register: no auth → 400 (validation), not 401")
    void register_noAuth_isNotUnauthorized() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/user/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andReturn();
        assertNotEquals(401, result.getResponse().getStatus(),
                "Public endpoint /register must not block with 401");
    }

    @Test
    @DisplayName("POST /login: no auth → 400 (validation), not 401")
    void login_noAuth_isNotUnauthorized() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/user/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andReturn();
        assertNotEquals(401, result.getResponse().getStatus(),
                "Public endpoint /login must not block with 401");
    }

    @Test
    @DisplayName("POST /send-otp: no auth → 400 (validation), not 401")
    void sendOtp_noAuth_isNotUnauthorized() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/user/send-otp")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andReturn();
        assertNotEquals(401, result.getResponse().getStatus(),
                "Public endpoint /send-otp must not block with 401");
    }

    @Test
    @DisplayName("POST /verify-otp: no auth → 400 (validation), not 401")
    void verifyOtp_noAuth_isNotUnauthorized() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/user/verify-otp")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andReturn();
        assertNotEquals(401, result.getResponse().getStatus(),
                "Public endpoint /verify-otp must not block with 401");
    }

    @Test
    @DisplayName("POST /email/send-otp: no auth → not 401")
    void sendEmailOtp_noAuth_isNotUnauthorized() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/user/email/send-otp")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andReturn();
        assertNotEquals(401, result.getResponse().getStatus(),
                "Email OTP endpoint must be accessible before account activation");
    }

    @Test
    @DisplayName("GET /email/verification-status: no auth → 401")
    void emailVerificationStatus_noAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/user/email/verification-status"))
                .andExpect(status().isUnauthorized());
    }

    // ─── Protected endpoints – must return 401 when unauthenticated ────────

    @Test
    @DisplayName("GET /profile: no auth → 401 Unauthorized")
    void profile_noAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/user/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("PUT /profile: no auth → 401 Unauthorized")
    void updateProfile_noAuth_returns401() throws Exception {
        mockMvc.perform(put("/api/v1/user/profile")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /logout: no auth → 401 Unauthorized")
    void logout_noAuth_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/user/logout").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /logout-all: no auth → 401 Unauthorized")
    void logoutAll_noAuth_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/user/logout-all").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    // ─── Token-based public endpoints ────────────────────────────────────────

    @Test
    @DisplayName("POST /forgot-password: no auth → 200")
    void forgotPassword_noAuth_isAllowed() throws Exception {
        mockMvc.perform(post("/api/v1/user/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /reset-password: no auth → 200")
    void resetPassword_noAuth_isAllowed() throws Exception {
        mockMvc.perform(post("/api/v1/user/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resetToken\":\"tok\",\"newPassword\":\"NewP@ssw0rd1\",\"confirmPassword\":\"NewP@ssw0rd1\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /refresh-token: no access token → 200")
    void refreshToken_noAccessToken_isAllowed() throws Exception {
        mockMvc.perform(post("/api/v1/user/refresh-token")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"some-token\"}"))
                .andExpect(status().isOk());
    }

    // ─── CORS pre-flight (OPTIONS) ────────────────────────────────────────────

    @Test
    @DisplayName("OPTIONS request to any endpoint: always permitted (CORS pre-flight)")
    void optionsRequest_anyEndpoint_isPermitted() throws Exception {
        MvcResult result = mockMvc.perform(options("/api/v1/user/profile")).andReturn();
        assertNotEquals(401, result.getResponse().getStatus(),
                "OPTIONS pre-flight requests must always be allowed by SecurityConfig");
    }
}
