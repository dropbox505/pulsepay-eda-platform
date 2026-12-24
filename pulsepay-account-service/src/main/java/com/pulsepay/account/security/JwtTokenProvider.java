package com.pulsepay.account.security;

import com.pulsepay.account.constants.SecurityConstants;
import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.List;
import java.util.function.Function;

/**
 * JWT utility component responsible for generating, validating, and parsing JWT tokens for customer authentication.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Component
@Slf4j
public class JwtTokenProvider {

    private static final long TOKEN_EXPIRY_MS = 86400000L; // 24 hours

    @Value("${jwt.secret}")
    private String jwtSecret;

    /**
     * Generates a JWT token for the given customer with specified roles.
     */
    public String generateToken(String customerId, List<String> roles) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + TOKEN_EXPIRY_MS);

        return Jwts.builder()
            .subject(customerId)
            .claim(SecurityConstants.JWT_ROLES_CLAIM, roles)
            .claim(SecurityConstants.JWT_CUSTOMER_ID_CLAIM, customerId)
            .claim(SecurityConstants.JWT_TYPE_CLAIM, SecurityConstants.ACCESS_TOKEN_TYPE)
            .issuedAt(now)
            .expiration(expiryDate)
            .signWith(getSigningKey(), Jwts.SIG.HS256)
            .compact();
    }

    /**
     * Validates the JWT token.
     */
    public boolean validateToken(String token) {
        try {
            Claims claims = Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
            Object type = claims.get(SecurityConstants.JWT_TYPE_CLAIM);
            if (type != null && !SecurityConstants.ACCESS_TOKEN_TYPE.equals(type)) {
                log.warn("JWT token type is not ACCESS");
                return false;
            }
            return true;
        } catch (ExpiredJwtException ex) {
            log.warn("JWT token is expired: {}", ex.getMessage());
        } catch (UnsupportedJwtException ex) {
            log.warn("JWT token is unsupported: {}", ex.getMessage());
        } catch (MalformedJwtException ex) {
            log.warn("JWT token is malformed: {}", ex.getMessage());
        } catch (SecurityException ex) {
            log.warn("JWT token signature is invalid: {}", ex.getMessage());
        } catch (IllegalArgumentException ex) {
            log.warn("JWT token claims string is empty: {}", ex.getMessage());
        }
        return false;
    }

    /**
     * Extracts the customer ID from the token.
     */
    public String extractCustomerId(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    /**
     * Extracts the roles from the token.
     */
    public List<String> extractRoles(String token) {
        Claims claims = extractAllClaims(token);
        Object rolesClaim = claims.get(SecurityConstants.JWT_ROLES_CLAIM);
        if (!(rolesClaim instanceof List<?> roles)) {
            return List.of();
        }
        return roles.stream()
            .filter(role -> role instanceof String)
            .map(role -> (String) role)
            .filter(role -> !role.isBlank())
            .toList();
    }

    /**
     * Extracts the expiration date from the token.
     */
    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    /**
     * Checks if the token is expired.
     */
    public boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    /** Extracts a specific claim from a JWT token using the provided claims resolver function. */
    private <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    /** Parses and returns all claims from the JWT token after signature verification. */
    private Claims extractAllClaims(String token) {
        return Jwts.parser()
            .verifyWith(getSigningKey())
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    /** Decodes the Base64-encoded JWT secret and returns an HMAC-SHA256 signing key. */
    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtSecret);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
