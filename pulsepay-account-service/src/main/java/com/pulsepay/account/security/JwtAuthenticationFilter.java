package com.pulsepay.account.security;

import com.pulsepay.account.constants.HttpHeaderConstants;
import com.pulsepay.account.constants.SecurityConstants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Servlet filter that extracts and validates JWT tokens from incoming requests and populates the security context.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {


    private final JwtTokenProvider jwtTokenProvider;

    /** Validates the JWT from the Authorization header and sets the authentication in the security context. */
    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        try {
            String jwt = extractJwtFromRequest(request);

            if (StringUtils.hasText(jwt) && jwtTokenProvider.validateToken(jwt)) {
                String customerId = jwtTokenProvider.extractCustomerId(jwt);
                List<String> roles = jwtTokenProvider.extractRoles(jwt);

                List<SimpleGrantedAuthority> authorities = (roles == null ? List.<String>of() : roles).stream()
                    .filter(role -> role != null && !role.isBlank())
                    .map(SimpleGrantedAuthority::new)
                    .collect(Collectors.toList());

                UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(customerId, null, authorities);
                authentication.setDetails(new WebAuthenticationDetails(request));

                SecurityContextHolder.getContext().setAuthentication(authentication);
                log.debug("JWT authentication set for customerId: {}", customerId);
            }
        } catch (Exception ex) {
            log.error("Could not set user authentication in security context", ex);
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    /** Extracts the JWT string from the Authorization Bearer header, returning null if absent or malformed. */
    private String extractJwtFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader(HttpHeaderConstants.AUTHORIZATION);
        if (StringUtils.hasText(bearerToken)
                && bearerToken.length() > SecurityConstants.BEARER_PREFIX.length()
                && bearerToken.regionMatches(true, 0, SecurityConstants.BEARER_PREFIX, 0,
                        SecurityConstants.BEARER_PREFIX.length())) {
            String jwt = bearerToken.substring(SecurityConstants.BEARER_PREFIX.length()).trim();
            return StringUtils.hasText(jwt) ? jwt : null;
        }
        return null;
    }
}
