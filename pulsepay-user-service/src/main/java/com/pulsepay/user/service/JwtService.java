package com.pulsepay.user.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import com.pulsepay.user.constants.SecurityConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.pulsepay.user.entity.User;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Service for generating, parsing, and validating JWT access tokens for the User Service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.access-token.expiration}")
    private long accessTokenExpiration;

    @Value("${jwt.issuer}")
    private String issuer;

    private SecretKey signingKey;

    /** Decodes the Base64 JWT secret and initialises the HMAC-SHA256 signing key after bean construction. */
    @PostConstruct
    private void init() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtSecret);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    /** Generates a signed JWT access token for the given user, embedding user ID, email, type, and expiry. */
    public String generateAccessToken(User user) {
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(user.getId())
                .claim(SecurityConstants.JWT_EMAIL_CLAIM, user.getEmail())
                .claim(SecurityConstants.JWT_TYPE_CLAIM, SecurityConstants.ACCESS_TOKEN_TYPE)
                .claim(SecurityConstants.JWT_ROLES_CLAIM, List.of(SecurityConstants.CUSTOMER_ROLE))
                .issuer(issuer)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + getAccessTokenExpiration()))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    /** Parses the given JWT and returns all its claims after signature verification. */
    public Claims extractAllClaims(String token) {
        return Jwts.parser().verifyWith(signingKey).build()
                .parseSignedClaims(token).getPayload();
    }

    /** Extracts the user ID from the JWT subject claim. */
    public String extractUserId(String token) {
        return extractAllClaims(token).getSubject();
    }

    /** Extracts the JWT ID (jti) claim used for token blacklisting. */
    public String extractJti(String token) {
        return extractAllClaims(token).getId();
    }

    /** Extracts the expiration date from the given JWT. */
    public Date extractExpiration(String token) {
        return extractAllClaims(token).getExpiration();
    }

    public long getAccessTokenExpiration() {
        return Math.min(accessTokenExpiration, SecurityConstants.MAX_ACCESS_TOKEN_LIFETIME_MILLIS);
    }

    /** Returns true if the token parses successfully and has type claim equal to ACCESS. */
    public boolean isTokenValid(String token) {
        try {
            Claims c = extractAllClaims(token);
            return SecurityConstants.ACCESS_TOKEN_TYPE.equals(
                    c.get(SecurityConstants.JWT_TYPE_CLAIM, String.class));
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /** Returns the remaining milliseconds before the token expires, or zero if already expired. */
    public long getRemainingExpiry(String token) {
        return Math.max(0, extractExpiration(token).getTime() - System.currentTimeMillis());
    }
}
