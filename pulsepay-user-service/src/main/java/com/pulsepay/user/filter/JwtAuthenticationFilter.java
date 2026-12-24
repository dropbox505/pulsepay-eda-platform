package com.pulsepay.user.filter;

import com.pulsepay.user.constants.SecurityConstants;
import com.pulsepay.user.service.AuthService;
import com.pulsepay.user.service.JwtService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Security filter that validates JWT bearer tokens on every request and sets the Spring Security authentication context.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final AuthService authService;

    /** Extracts and validates the JWT from the Authorization header, then populates the security context if valid. */
    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain)
            throws ServletException, IOException {

        String token = extractToken(request);
        if (token == null) { chain.doFilter(request, response); return; }

        try {
            if (!jwtService.isTokenValid(token)) { chain.doFilter(request, response); return; }

            String jti = jwtService.extractJti(token);
            if (authService.isTokenBlacklisted(jti)) {
                chain.doFilter(request, response);
                return;
            }

            String userId = jwtService.extractUserId(token);
            if (userId != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails ud = userDetailsService.loadUserByUsername(userId);
                if (ud.isEnabled() && ud.isAccountNonLocked()
                        && ud.isAccountNonExpired() && ud.isCredentialsNonExpired()) {
                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(ud, null, ud.getAuthorities());
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        } catch (JwtException e) {
            log.debug("JWT validation failed: {}", e.getMessage());
        } catch (Exception e) {
            log.error("Auth filter error: {}", e.getMessage());
        }

        chain.doFilter(request, response);
    }

    /** Extracts the raw JWT string from the Authorization Bearer header, returning null if absent. */
    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        return (StringUtils.hasText(header) && header.startsWith(SecurityConstants.BEARER_PREFIX))
                ? header.substring(SecurityConstants.BEARER_PREFIX.length())
                : null;
    }
}
