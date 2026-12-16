package com.pulsepay.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * JWT token provider that validates Bearer tokens and extracts user claims for propagation to downstream services using HMAC-SHA256.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Component
public class JwtTokenProvider {

    @Value("${jwt.secret:banking-eda-secret-key-must-be-at-least-256-bits-long-for-hs256}")
    private String jwtSecret;

    @Value("${jwt.expiration:86400000}")
    private long jwtExpiration;

    @Value("${jwt.issuer:banking-eda-platform}")
    private String jwtIssuer;

    @Value("${jwt.audience:pulsepay-api}")
    private String jwtAudience;

    @Value("${jwt.clock-skew-seconds:30}")
    private long jwtClockSkewSeconds;

    private SecretKey signingKey;

    /** Initializes the HMAC-SHA256 signing key from the configured JWT secret after bean construction. */
    @PostConstruct
    public void init() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtSecret);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        log.info("JwtTokenProvider initialized with issuer '{}'", jwtIssuer);
    }

    /**
     * Validates that the token is well-formed, properly signed, and not expired.
     *
     * @param token raw JWT string (without "Bearer " prefix)
     * @return {@code true} if the token is valid
     */
    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (ExpiredJwtException ex) {
            log.warn("JWT token is expired: {}", ex.getMessage());
        } catch (UnsupportedJwtException ex) {
            log.warn("JWT token is unsupported: {}", ex.getMessage());
        } catch (MalformedJwtException ex) {
            log.warn("JWT token is malformed: {}", ex.getMessage());
        } catch (SignatureException ex) {
            log.warn("JWT signature validation failed: {}", ex.getMessage());
        } catch (IllegalArgumentException ex) {
            log.warn("JWT token is null or empty: {}", ex.getMessage());
        } catch (JwtException ex) {
            log.warn("JWT validation error: {}", ex.getMessage());
        }
        return false;
    }

    /**
     * Extracts the subject (username / user-id) from the token.
     *
     * @param token raw JWT string
     * @return the subject claim value
     */
    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    /**
     * Extracts the roles claim from the token.
     * Expects roles stored as a {@code List<String>} under the "roles" claim key.
     *
     * @param token raw JWT string
     * @return list of role strings, or empty list if the claim is absent
     */
    @SuppressWarnings("unchecked")
    public List<String> extractRoles(String token) {
        Claims claims = parseClaims(token);
        Object roles = claims.get("roles");
        if (roles instanceof List<?> roleList) {
            return (List<String>) roleList;
        }
        return Collections.emptyList();
    }

    /**
     * Extracts the user ID from the token (stored as "userId" claim or falls back to subject).
     *
     * @param token raw JWT string
     * @return user ID string
     */
    public String extractUserId(String token) {
        Claims claims = parseClaims(token);
        String userId = claims.get("userId", String.class);
        return userId != null ? userId : claims.getSubject();
    }

    /**
     * Extracts the expiration date from the token.
     *
     * @param token raw JWT string
     * @return expiration {@link Date}
     */
    public Date extractExpiration(String token) {
        return parseClaims(token).getExpiration();
    }

    /**
     * Extracts the JWT ID (jti) claim used for blacklist checks.
     *
     * @param token raw JWT string
     * @return the jti claim, or {@code null} if absent
     */
    public String extractJti(String token) {
        return parseClaims(token).getId();
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /** Parses and returns the JWT claims payload after verifying the token signature. */
    private Claims parseClaims(String token) {
        io.jsonwebtoken.JwtParserBuilder parser = Jwts.parser()
                .verifyWith(signingKey)
                .clockSkewSeconds(jwtClockSkewSeconds);
        if (jwtIssuer != null && !jwtIssuer.isBlank()) {
            parser.requireIssuer(jwtIssuer);
        }
        if (jwtAudience != null && !jwtAudience.isBlank()) {
            parser.requireAudience(jwtAudience);
        }
        return parser.build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
