package com.pulsepay.user.service;

import com.pulsepay.user.entity.User;
import com.pulsepay.user.enums.UserStatus;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("JwtService Unit Tests")
class JwtServiceTest {

    // Base64 of "test-dev-jwt-secret-key-for-local-development-only" (50 chars = 400 bits > 256 bits required)
    private static final String TEST_SECRET =
            "dGVzdC1kZXYtand0LXNlY3JldC1rZXktZm9yLWxvY2FsLWRldmVsb3BtZW50LW9ubHk=";
    private static final long ACCESS_TOKEN_EXPIRATION = 86_400_000L; // configured 24 hours
    private static final String ISSUER = "pulsepay-test";

    private JwtService jwtService;
    private User testUser;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtService, "accessTokenExpiration", ACCESS_TOKEN_EXPIRATION);
        ReflectionTestUtils.setField(jwtService, "issuer", ISSUER);
        // Invoke @PostConstruct init() to initialise the signing key
        ReflectionTestUtils.invokeMethod(jwtService, "init");

        testUser = User.builder()
                .id("user-id-123")
                .firstName("Jane")
                .lastName("Doe")
                .email("jane.doe@example.com")
                .phoneNumber("+919876543210")
                .passwordHash("hashed-password")
                .status(UserStatus.ACTIVE)
                .emailVerified(true)
                .phoneVerified(true)
                .build();
    }

    // ─── generateAccessToken ───────────────────────────────────────────────────

    @Test
    @DisplayName("generateAccessToken: returns a non-blank JWT string")
    void generateAccessToken_returnsNonBlankJwt() {
        String token = jwtService.generateAccessToken(testUser);
        assertNotNull(token);
        assertFalse(token.isBlank());
        // JWT consists of three Base64 segments separated by dots
        assertEquals(3, token.split("\\.").length);
    }

    // ─── extractUserId ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("extractUserId: returns the user's id as JWT subject")
    void extractUserId_returnsCorrectSubject() {
        String token = jwtService.generateAccessToken(testUser);
        assertEquals(testUser.getId(), jwtService.extractUserId(token));
    }

    // ─── extractAllClaims ──────────────────────────────────────────────────────

    @Test
    @DisplayName("extractAllClaims: contains email and type=ACCESS claims")
    void extractAllClaims_containsEmailAndTypeClaims() {
        String token = jwtService.generateAccessToken(testUser);
        Claims claims = jwtService.extractAllClaims(token);

        assertEquals(testUser.getEmail(), claims.get("email", String.class));
        assertEquals("ACCESS", claims.get("type", String.class));
        assertEquals(List.of("ROLE_CUSTOMER"), claims.get("roles", List.class));
        assertEquals(ISSUER, claims.getIssuer());
    }

    // ─── extractJti ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("extractJti: returns a valid UUID string")
    void extractJti_returnsNonNullUuid() {
        String token = jwtService.generateAccessToken(testUser);
        String jti = jwtService.extractJti(token);

        assertNotNull(jti);
        assertDoesNotThrow(() -> UUID.fromString(jti),
                "JTI should be a parseable UUID");
    }

    @Test
    @DisplayName("extractJti: different tokens for same user have different JTIs")
    void extractJti_uniquePerToken() {
        String token1 = jwtService.generateAccessToken(testUser);
        String token2 = jwtService.generateAccessToken(testUser);
        assertNotEquals(jwtService.extractJti(token1), jwtService.extractJti(token2));
    }

    // ─── extractExpiration ─────────────────────────────────────────────────────

    @Test
    @DisplayName("extractExpiration: expiry is in the future")
    void extractExpiration_isFutureDated() {
        String token = jwtService.generateAccessToken(testUser);
        Date expiration = jwtService.extractExpiration(token);

        assertNotNull(expiration);
        assertTrue(expiration.after(new Date()),
                "Token expiration should be in the future");
        assertTrue(expiration.getTime() - System.currentTimeMillis() <= 900_000L,
                "Access-token lifetime must be capped at 15 minutes");
    }

    // ─── isTokenValid ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("isTokenValid: returns true for a freshly generated ACCESS token")
    void isTokenValid_trueForFreshToken() {
        String token = jwtService.generateAccessToken(testUser);
        assertTrue(jwtService.isTokenValid(token));
    }

    @Test
    @DisplayName("isTokenValid: returns false for a malformed / garbage string")
    void isTokenValid_falseForGarbageToken() {
        assertFalse(jwtService.isTokenValid("not-a-jwt-at-all"));
    }

    @Test
    @DisplayName("isTokenValid: returns false for a token with expired expiry")
    void isTokenValid_falseForExpiredToken() {
        JwtService shortLivedService = new JwtService();
        ReflectionTestUtils.setField(shortLivedService, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(shortLivedService, "accessTokenExpiration", -1L); // 1 ms in the past
        ReflectionTestUtils.setField(shortLivedService, "issuer", ISSUER);
        ReflectionTestUtils.invokeMethod(shortLivedService, "init");

        String expiredToken = shortLivedService.generateAccessToken(testUser);
        // The same signing key is used, so the main service can try to parse it;
        // JJWT will throw ExpiredJwtException → isTokenValid returns false.
        assertFalse(jwtService.isTokenValid(expiredToken));
    }

    @Test
    @DisplayName("isTokenValid: returns false for null / empty string")
    void isTokenValid_falseForBlankToken() {
        assertFalse(jwtService.isTokenValid(""));
    }

    // ─── getRemainingExpiry ────────────────────────────────────────────────────

    @Test
    @DisplayName("getRemainingExpiry: returns positive milliseconds for a fresh token")
    void getRemainingExpiry_positiveForFreshToken() {
        String token = jwtService.generateAccessToken(testUser);
        long remaining = jwtService.getRemainingExpiry(token);
        assertTrue(remaining > 0, "Remaining expiry should be > 0 for a fresh token");
        assertTrue(remaining <= ACCESS_TOKEN_EXPIRATION,
                "Remaining expiry should not exceed the configured expiration");
    }

    // ─── getAccessTokenExpiration ─────────────────────────────────────────────

    @Test
    @DisplayName("getAccessTokenExpiration: returns the capped access-token lifetime")
    void getAccessTokenExpiration_returnsConfiguredValue() {
        assertEquals(900_000L, jwtService.getAccessTokenExpiration());
    }

    // ─── generateAccessToken with null firstName ───────────────────────────────

    @Test
    @DisplayName("generateAccessToken: user with null firstName still produces a valid JWT (firstName not embedded)")
    void generateAccessToken_userWithNullFirstName_tokenStillGenerated() {
        // generateAccessToken embeds id and email only; null firstName must not throw
        User nullFnUser = User.builder()
                .id("user-id-null-fn")
                .firstName(null)
                .lastName("Doe")
                .email("null.fn@example.com")
                .phoneNumber("+919876543211")
                .passwordHash("hashed")
                .status(UserStatus.ACTIVE)
                .emailVerified(true)
                .phoneVerified(true)
                .build();

        assertDoesNotThrow(() -> {
            String token = jwtService.generateAccessToken(nullFnUser);
            assertNotNull(token);
            assertEquals(3, token.split("\\.").length, "JWT must have 3 segments");
        });
    }

    // ─── isTokenValid: REFRESH type claim ─────────────────────────────────────

    @Test
    @DisplayName("isTokenValid: returns false for a token whose type claim is REFRESH")
    void isTokenValid_falseForRefreshTypeToken() {
        // Build a valid JWT with the same signing key but type=REFRESH instead of ACCESS
        byte[] keyBytes = Decoders.BASE64.decode(TEST_SECRET);
        SecretKey key = Keys.hmacShaKeyFor(keyBytes);
        String refreshTypeToken = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(testUser.getId())
                .claim("email", testUser.getEmail())
                .claim("type", "REFRESH")
                .issuer(ISSUER)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + ACCESS_TOKEN_EXPIRATION))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        assertFalse(jwtService.isTokenValid(refreshTypeToken),
                "A REFRESH-type token must not pass the ACCESS-type validity check");
    }

    // ─── isTokenValid / extractAllClaims: wrong signing key ───────────────────

    /** A 44-byte (352-bit) alternative secret used to test cross-key signature rejection. */
    private static final String DIFFERENT_SECRET =
            "YWx0ZXJuYXRlU2VjcmV0S2V5Rm9yVGVzdGluZ1B1cnBvc2VzT25seVRlc3Q=";

    @Test
    @DisplayName("isTokenValid: returns false for a token signed with a different key")
    void isTokenValid_falseForTokenSignedWithDifferentKey() {
        JwtService foreignService = new JwtService();
        ReflectionTestUtils.setField(foreignService, "jwtSecret", DIFFERENT_SECRET);
        ReflectionTestUtils.setField(foreignService, "accessTokenExpiration", ACCESS_TOKEN_EXPIRATION);
        ReflectionTestUtils.setField(foreignService, "issuer", ISSUER);
        ReflectionTestUtils.invokeMethod(foreignService, "init");

        String foreignToken = foreignService.generateAccessToken(testUser);

        assertFalse(jwtService.isTokenValid(foreignToken),
                "A token signed with a different key must be rejected by the main service");
    }

    @Test
    @DisplayName("extractAllClaims: throws JwtException for a token signed with a different key")
    void extractAllClaims_wrongSignatureToken_throwsJwtException() {
        JwtService foreignService = new JwtService();
        ReflectionTestUtils.setField(foreignService, "jwtSecret", DIFFERENT_SECRET);
        ReflectionTestUtils.setField(foreignService, "accessTokenExpiration", ACCESS_TOKEN_EXPIRATION);
        ReflectionTestUtils.setField(foreignService, "issuer", ISSUER);
        ReflectionTestUtils.invokeMethod(foreignService, "init");

        String foreignToken = foreignService.generateAccessToken(testUser);

        assertThrows(JwtException.class, () -> jwtService.extractAllClaims(foreignToken),
                "extractAllClaims must throw JwtException when signature verification fails");
    }

    // ─── getRemainingExpiry: near-expiry token ────────────────────────────────

    @Test
    @DisplayName("getRemainingExpiry: returns non-negative value for a token with ~5 s remaining")
    void getRemainingExpiry_nearExpiryToken_nonNegative() {
        JwtService nearExpiryService = new JwtService();
        ReflectionTestUtils.setField(nearExpiryService, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(nearExpiryService, "accessTokenExpiration", 5_000L);
        ReflectionTestUtils.setField(nearExpiryService, "issuer", ISSUER);
        ReflectionTestUtils.invokeMethod(nearExpiryService, "init");

        // Token generated and queried immediately; should still be valid with ≤5 s left
        String token = nearExpiryService.generateAccessToken(testUser);
        long remaining = jwtService.getRemainingExpiry(token);

        assertTrue(remaining >= 0, "getRemainingExpiry must never return a negative value");
        assertTrue(remaining <= 5_000L, "Remaining must not exceed the configured expiry window");
    }
}
