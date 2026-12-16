package com.pulsepay.gateway.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for JwtTokenProvider.
 * Uses ReflectionTestUtils to inject @Value fields and invoke @PostConstruct init().
 */
@ExtendWith(MockitoExtension.class)
class JwtTokenProviderTest {

    // Base64-encoded key with at least 256 bits for HS256
    private static final String TEST_SECRET =
            "YmFua2luZy1lZGEtc2VjcmV0LWtleS1tdXN0LWJlLWF0LWxlYXN0LTI1Ni1iaXRzLWxvbmctZm9yLWhzMjU2";
    private static final long TEST_EXPIRATION = 86_400_000L; // 24 hours
    private static final String TEST_ISSUER = "test-issuer";

    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtExpiration", TEST_EXPIRATION);
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtIssuer", null);
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtAudience", null);
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtClockSkewSeconds", 0L);
        // Invoke @PostConstruct to initialise the signing key
        ReflectionTestUtils.invokeMethod(jwtTokenProvider, "init");
    }

    // -------------------------------------------------------------------------
    // validateToken tests
    // -------------------------------------------------------------------------

    @Test
    void validateToken_validToken_returnsTrue() {
        String token = buildValidToken("user123", List.of("USER"), UUID.randomUUID().toString());

        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
    }

    @Test
    void validateToken_expiredToken_returnsFalse() {
        String token = buildExpiredToken("user123");

        assertThat(jwtTokenProvider.validateToken(token)).isFalse();
    }

    @Test
    void validateToken_invalidSignature_returnsFalse() {
        // Sign with a different secret
        String otherSecret = "completely-different-secret-key-for-test-purposes-hs256";
        SecretKey otherKey = Keys.hmacShaKeyFor(otherSecret.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .subject("user123")
                .expiration(new Date(System.currentTimeMillis() + TEST_EXPIRATION))
                .signWith(otherKey)
                .compact();

        assertThat(jwtTokenProvider.validateToken(token)).isFalse();
    }

    @Test
    void validateToken_malformedToken_returnsFalse() {
        assertThat(jwtTokenProvider.validateToken("not.a.valid.jwt.at.all")).isFalse();
    }

    @Test
    void validateToken_nullToken_returnsFalse() {
        assertThat(jwtTokenProvider.validateToken(null)).isFalse();
    }

    @Test
    void validateToken_emptyToken_returnsFalse() {
        assertThat(jwtTokenProvider.validateToken("")).isFalse();
    }

    // -------------------------------------------------------------------------
    // extractUsername tests
    // -------------------------------------------------------------------------

    @Test
    void extractUsername_returnsSubjectClaim() {
        String token = buildValidToken("alice", List.of("ADMIN"), UUID.randomUUID().toString());

        assertThat(jwtTokenProvider.extractUsername(token)).isEqualTo("alice");
    }

    // -------------------------------------------------------------------------
    // extractUserId tests
    // -------------------------------------------------------------------------

    @Test
    void extractUserId_withUserIdClaim_returnsUserId() {
        SecretKey key = signingKey();
        String token = Jwts.builder()
                .subject("alice")
                .claim("userId", "user-uuid-999")
                .expiration(new Date(System.currentTimeMillis() + TEST_EXPIRATION))
                .signWith(key)
                .compact();

        assertThat(jwtTokenProvider.extractUserId(token)).isEqualTo("user-uuid-999");
    }

    @Test
    void extractUserId_withoutUserIdClaim_fallsBackToSubject() {
        SecretKey key = signingKey();
        // No "userId" claim — should fall back to subject
        String token = Jwts.builder()
                .subject("fallback-user")
                .expiration(new Date(System.currentTimeMillis() + TEST_EXPIRATION))
                .signWith(key)
                .compact();

        assertThat(jwtTokenProvider.extractUserId(token)).isEqualTo("fallback-user");
    }

    // -------------------------------------------------------------------------
    // extractRoles tests
    // -------------------------------------------------------------------------

    @Test
    void extractRoles_returnRolesFromClaim() {
        String token = buildValidToken("user123", List.of("USER", "ADMIN"), UUID.randomUUID().toString());

        List<String> roles = jwtTokenProvider.extractRoles(token);

        assertThat(roles).containsExactlyInAnyOrder("USER", "ADMIN");
    }

    @Test
    void extractRoles_noRolesClaim_returnsEmptyList() {
        SecretKey key = signingKey();
        String token = Jwts.builder()
                .subject("user123")
                .expiration(new Date(System.currentTimeMillis() + TEST_EXPIRATION))
                .signWith(key)
                .compact();

        List<String> roles = jwtTokenProvider.extractRoles(token);

        assertThat(roles).isEmpty();
    }

    // -------------------------------------------------------------------------
    // extractJti tests
    // -------------------------------------------------------------------------

    @Test
    void extractJti_returnsNonNullUuidFromToken() {
        String jti = UUID.randomUUID().toString();
        String token = buildValidToken("user123", List.of("USER"), jti);

        String extracted = jwtTokenProvider.extractJti(token);

        assertThat(extracted).isEqualTo(jti);
    }

    @Test
    void extractJti_noJtiClaim_returnsNull() {
        SecretKey key = signingKey();
        String token = Jwts.builder()
                .subject("user123")
                .expiration(new Date(System.currentTimeMillis() + TEST_EXPIRATION))
                .signWith(key)
                .compact();

        // No id() set → getId() returns null
        String jti = jwtTokenProvider.extractJti(token);
        assertThat(jti).isNull();
    }

    // -------------------------------------------------------------------------
    // extractExpiration tests
    // -------------------------------------------------------------------------

    @Test
    void extractExpiration_returnsFutureDate() {
        String token = buildValidToken("user123", List.of("USER"), UUID.randomUUID().toString());

        java.util.Date expiration = jwtTokenProvider.extractExpiration(token);

        assertThat(expiration).isAfter(new java.util.Date());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private String buildValidToken(String subject, List<String> roles, String jti) {
        SecretKey key = signingKey();
        return Jwts.builder()
                .subject(subject)
                .claim("userId", subject)
                .claim("roles", roles)
                .id(jti)
                .expiration(new Date(System.currentTimeMillis() + TEST_EXPIRATION))
                .signWith(key)
                .compact();
    }

    private String buildExpiredToken(String subject) {
        SecretKey key = signingKey();
        return Jwts.builder()
                .subject(subject)
                .expiration(new Date(System.currentTimeMillis() - 1_000L)) // already expired
                .signWith(key)
                .compact();
    }

    private SecretKey signingKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
    }

    // -------------------------------------------------------------------------
    // Additional tests
    // -------------------------------------------------------------------------

    @Test
    void validateToken_veryLongToken_returnsFalse() {
        // A string of 10 000 'a' chars is not a valid JWT
        String veryLongToken = "a".repeat(10_000);

        assertThat(jwtTokenProvider.validateToken(veryLongToken)).isFalse();
    }

    @Test
    void validateToken_roundTrip_generateAndValidate() {
        SecretKey key = signingKey();
        String token = Jwts.builder()
                .subject("roundtrip-user")
                .claim("userId", "user-rt-01")
                .claim("roles", List.of("USER"))
                .id(UUID.randomUUID().toString())
                .expiration(new Date(System.currentTimeMillis() + TEST_EXPIRATION))
                .signWith(key)
                .compact();

        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        assertThat(jwtTokenProvider.extractUsername(token)).isEqualTo("roundtrip-user");
        assertThat(jwtTokenProvider.extractUserId(token)).isEqualTo("user-rt-01");
    }

    @Test
    void extractRoles_emptyRolesList_returnsEmptyList() {
        SecretKey key = signingKey();
        String token = Jwts.builder()
                .subject("user123")
                .claim("roles", List.of())
                .expiration(new Date(System.currentTimeMillis() + TEST_EXPIRATION))
                .signWith(key)
                .compact();

        List<String> roles = jwtTokenProvider.extractRoles(token);

        assertThat(roles).isEmpty();
    }

    @Test
    void extractExpiration_expiredToken_throwsException() {
        String expiredToken = buildExpiredToken("user123");

        // parseClaims throws ExpiredJwtException for expired tokens —
        // callers must validateToken() first before extracting claims.
        assertThatThrownBy(() -> jwtTokenProvider.extractExpiration(expiredToken))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void extractUserId_noUserIdClaim_fallsBackToSubjectCorrectly() {
        SecretKey key = signingKey();
        String token = Jwts.builder()
                .subject("fallback-subject")
                .expiration(new Date(System.currentTimeMillis() + TEST_EXPIRATION))
                .signWith(key)
                .compact();

        // No "userId" claim present — extractUserId should fall back to subject
        assertThat(jwtTokenProvider.extractUserId(token)).isEqualTo("fallback-subject");
    }
}
