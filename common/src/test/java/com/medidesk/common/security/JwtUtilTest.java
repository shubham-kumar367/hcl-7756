package com.medidesk.common.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    private static final String TEST_SECRET = "medidesk-test-jwt-secret-key-at-least-32-bytes";

    @Test
    void generateAndParseToken_returnsExpectedClaims() {
        JwtUtil jwtUtil = new JwtUtil(TEST_SECRET, 3600000L);

        String token = jwtUtil.generateToken(42L, "patient@medidesk.test", "PATIENT");

        assertTrue(jwtUtil.isTokenValid(token));
        assertEquals(42L, jwtUtil.extractUserId(token));
        assertEquals("patient@medidesk.test", jwtUtil.extractEmail(token));
        assertEquals("PATIENT", jwtUtil.extractRole(token));
    }

    @Test
    void expiredToken_isInvalid() {
        JwtUtil jwtUtil = new JwtUtil(TEST_SECRET, -1000L);

        String token = jwtUtil.generateToken(1L, "user@medidesk.test", "ADMIN");

        assertFalse(jwtUtil.isTokenValid(token));
    }

    @Test
    void tamperedToken_isInvalid() {
        JwtUtil jwtUtil = new JwtUtil(TEST_SECRET, 3600000L);
        String token = jwtUtil.generateToken(1L, "user@medidesk.test", "DOCTOR") + "tampered";

        assertFalse(jwtUtil.isTokenValid(token));
    }

    @Test
    void shortSecret_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> new JwtUtil("too-short", 3600000L));
    }
}
