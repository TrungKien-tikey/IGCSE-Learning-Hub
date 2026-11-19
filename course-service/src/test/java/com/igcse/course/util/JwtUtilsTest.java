package com.igcse.course.util;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilsTest {

    private static final String SECRET = "day-la-secret-key-cho-unit-test-it-nhat-256-bit";
    private static final String OTHER_SECRET = "day-la-secret-key-khac-cho-unit-test-256-bit";

    private JwtUtils jwtUtils;

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "secretKey", SECRET);
    }

    private String token(String secret, Date expiration) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject("kien@gmail.com")
                .claim("userId", 21L)
                .claim("role", "TEACHER")
                .claim("verificationStatus", "APPROVED")
                .setExpiration(expiration)
                .signWith(key)
                .compact();
    }

    private String validToken() {
        return token(SECRET, new Date(System.currentTimeMillis() + 60_000));
    }

    @Test
    void extractUserId_returnsNumericClaim() {
        assertEquals(21L, jwtUtils.extractUserId(validToken()));
    }

    @Test
    void extractRole_returnsRoleClaim() {
        assertEquals("TEACHER", jwtUtils.extractRole(validToken()));
    }

    @Test
    void extractUsername_returnsSubject() {
        assertEquals("kien@gmail.com", jwtUtils.extractUsername(validToken()));
    }

    @Test
    void extractVerificationStatus_returnsStatusClaim() {
        assertEquals("APPROVED", jwtUtils.extractVerificationStatus(validToken()));
    }

    @Test
    void extractExpiration_returnsExpirationDate() {
        assertNotNull(jwtUtils.extractExpiration(validToken()));
    }

    @Test
    void validateToken_acceptsValidToken() {
        assertTrue(jwtUtils.validateToken(validToken()));
    }

    @Test
    void validateToken_rejectsExpiredToken() {
        String expired = token(SECRET, new Date(System.currentTimeMillis() - 60_000));
        assertFalse(jwtUtils.validateToken(expired));
    }

    @Test
    void validateToken_rejectsTokenSignedWithAnotherSecret() {
        String wrongSignature = token(OTHER_SECRET, new Date(System.currentTimeMillis() + 60_000));
        assertFalse(jwtUtils.validateToken(wrongSignature));
    }

    @Test
    void validateToken_rejectsMalformedToken() {
        assertFalse(jwtUtils.validateToken("not-a-jwt"));
    }
}
