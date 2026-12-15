package com.pulsepay.account.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.pulsepay.account.security.JwtTokenProvider;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class JwtTokenProviderTest {

    // 256-bit base64-encoded secret for testing only
    private static final String SECRET =
            "dGVzdFNlY3JldEtleUZvclRlc3RpbmdQdXJwb3Nlc09ubHkxMjM0NTY3ODkwQUI=";

    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", SECRET);
    }

    @Test
    void generateToken_returns_non_null_token() {
        String token = provider.generateToken("CUST-001", List.of("ROLE_USER"));

        assertNotNull(token);
        assertEquals(3, token.split("\\.").length, "JWT must have 3 parts");
    }

    @Test
    void validateToken_valid_token_returns_true() {
        String token = provider.generateToken("CUST-001", List.of("ROLE_USER"));

        assertTrue(provider.validateToken(token));
    }

    @Test
    void validateToken_invalid_token_returns_false() {
        assertFalse(provider.validateToken("invalid.token.string"));
    }

    @Test
    void validateToken_malformed_returns_false() {
        assertFalse(provider.validateToken("not-a-jwt-at-all"));
    }

    @Test
    void validateToken_refresh_token_returns_false() {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
        String refreshToken = Jwts.builder()
                .subject("CUST-001")
                .claim("type", "REFRESH")
                .claim("roles", List.of("ROLE_CUSTOMER"))
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        assertFalse(provider.validateToken(refreshToken));
    }

    @Test
    void validateToken_expired_token_returns_false() {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
        String expiredToken = Jwts.builder()
                .subject("CUST-001")
                .expiration(new Date(System.currentTimeMillis() - 10_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        assertFalse(provider.validateToken(expiredToken));
    }

    @Test
    void extractCustomerId_returns_subject() {
        String token = provider.generateToken("CUST-001", List.of("ROLE_USER"));

        assertEquals("CUST-001", provider.extractCustomerId(token));
    }

    @Test
    void extractRoles_returns_roles() {
        String token = provider.generateToken("CUST-001", List.of("ROLE_USER", "ROLE_ADMIN"));

        List<String> roles = provider.extractRoles(token);

        assertNotNull(roles);
        assertTrue(roles.contains("ROLE_USER"));
        assertTrue(roles.contains("ROLE_ADMIN"));
    }

    @Test
    void extractRoles_missing_roles_returns_empty_list() {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
        String token = Jwts.builder()
                .subject("CUST-001")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        assertTrue(provider.extractRoles(token).isEmpty());
    }

    @Test
    void extractRoles_non_list_claim_returns_empty_list() {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
        String token = Jwts.builder()
                .subject("CUST-001")
                .claim("roles", "ROLE_USER")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        assertTrue(provider.extractRoles(token).isEmpty());
    }

    @Test
    void extractExpiration_returns_future_date() {
        String token = provider.generateToken("CUST-001", List.of("ROLE_USER"));

        Date expiration = provider.extractExpiration(token);

        assertNotNull(expiration);
        assertTrue(expiration.after(new Date()));
    }

    @Test
    void isTokenExpired_returns_false_for_fresh_token() {
        String token = provider.generateToken("CUST-001", List.of("ROLE_USER"));

        assertFalse(provider.isTokenExpired(token));
    }
}
