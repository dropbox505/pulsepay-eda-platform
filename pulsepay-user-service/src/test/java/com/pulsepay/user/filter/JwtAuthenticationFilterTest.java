package com.pulsepay.user.filter;

import com.pulsepay.user.service.AuthService;
import com.pulsepay.user.service.JwtService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.User;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private UserDetailsService userDetailsService;

    @Mock
    private AuthService authService;

    @InjectMocks
    private JwtAuthenticationFilter filter;

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private MockFilterChain chain;

    @BeforeEach
    void setUp() {
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        chain = new MockFilterChain();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void doFilterInternal_no_auth_header_chain_continues() throws Exception {
        filter.doFilterInternal(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void doFilterInternal_valid_non_blacklisted_token_sets_auth() throws Exception {
        request.addHeader("Authorization", "Bearer valid.jwt.token");

        UserDetails userDetails = User.withUsername("user-001")
                .password("unused")
                .authorities(Collections.emptyList())
                .build();

        when(jwtService.isTokenValid("valid.jwt.token")).thenReturn(true);
        when(jwtService.extractJti("valid.jwt.token")).thenReturn("jti-001");
        when(authService.isTokenBlacklisted("jti-001")).thenReturn(false);
        when(jwtService.extractUserId("valid.jwt.token")).thenReturn("user-001");
        when(userDetailsService.loadUserByUsername("user-001")).thenReturn(userDetails);

        filter.doFilterInternal(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getPrincipal()).isEqualTo(userDetails);
    }

    @Test
    void doFilterInternal_lockedAccount_doesNotSetAuthentication() throws Exception {
        request.addHeader("Authorization", "Bearer valid.jwt.token");
        UserDetails lockedUser = User.withUsername("user-001")
                .password("unused")
                .authorities(Collections.emptyList())
                .accountLocked(true)
                .build();

        when(jwtService.isTokenValid("valid.jwt.token")).thenReturn(true);
        when(jwtService.extractJti("valid.jwt.token")).thenReturn("jti-001");
        when(authService.isTokenBlacklisted("jti-001")).thenReturn(false);
        when(jwtService.extractUserId("valid.jwt.token")).thenReturn("user-001");
        when(userDetailsService.loadUserByUsername("user-001")).thenReturn(lockedUser);

        filter.doFilterInternal(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void doFilterInternal_disabledAccount_doesNotSetAuthentication() throws Exception {
        request.addHeader("Authorization", "Bearer valid.jwt.token");
        UserDetails disabledUser = User.withUsername("user-001")
                .password("unused")
                .authorities(Collections.emptyList())
                .disabled(true)
                .build();

        when(jwtService.isTokenValid("valid.jwt.token")).thenReturn(true);
        when(jwtService.extractJti("valid.jwt.token")).thenReturn("jti-001");
        when(authService.isTokenBlacklisted("jti-001")).thenReturn(false);
        when(jwtService.extractUserId("valid.jwt.token")).thenReturn("user-001");
        when(userDetailsService.loadUserByUsername("user-001")).thenReturn(disabledUser);

        filter.doFilterInternal(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void doFilterInternal_invalid_token_chain_continues_no_auth() throws Exception {
        request.addHeader("Authorization", "Bearer invalid.token");

        when(jwtService.isTokenValid("invalid.token")).thenReturn(false);

        filter.doFilterInternal(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void doFilterInternal_blacklisted_token_chain_continues() throws Exception {
        request.addHeader("Authorization", "Bearer blacklisted.token");

        when(jwtService.isTokenValid("blacklisted.token")).thenReturn(true);
        when(jwtService.extractJti("blacklisted.token")).thenReturn("jti-blacklisted");
        when(authService.isTokenBlacklisted("jti-blacklisted")).thenReturn(true);

        filter.doFilterInternal(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void doFilterInternal_jwt_exception_logged_chain_continues() throws Exception {
        request.addHeader("Authorization", "Bearer bad.token");

        when(jwtService.isTokenValid("bad.token")).thenThrow(new JwtException("bad token"));

        filter.doFilterInternal(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void doFilterInternal_bearer_prefix_stripped() throws Exception {
        request.addHeader("Authorization", "Bearer mytoken");

        when(jwtService.isTokenValid("mytoken")).thenReturn(false);

        filter.doFilterInternal(request, response, chain);

        verify(jwtService).isTokenValid("mytoken");
    }
}
