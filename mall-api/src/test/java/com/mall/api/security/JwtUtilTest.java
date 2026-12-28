package com.mall.api.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    private final JwtUtil jwtUtil = new JwtUtil("mall-mvp-jwt-secret-key-please-change-in-production-2026", 7);

    @Test
    void generateAndParseToken() {
        String token = jwtUtil.generateToken(42L, "alice", "ADMIN");
        LoginUser user = jwtUtil.parseToken(token);
        assertEquals(42L, user.getId());
        assertEquals("alice", user.getUsername());
        assertEquals("ADMIN", user.getRole());
        assertTrue(user.isAdmin());
    }

    @Test
    void parseInvalidTokenThrows() {
        assertThrows(Exception.class, () -> jwtUtil.parseToken("not-a-valid-token"));
    }

    @Test
    void parseTamperedTokenThrows() {
        String token = jwtUtil.generateToken(1L, "bob", "USER");
        String tampered = token.substring(0, token.length() - 2) + "xx";
        assertThrows(Exception.class, () -> jwtUtil.parseToken(tampered));
    }

    @Test
    void nonAdminUserIsNotAdmin() {
        String token = jwtUtil.generateToken(2L, "bob", "USER");
        LoginUser user = jwtUtil.parseToken(token);
        assertEquals("USER", user.getRole());
        assertEquals(false, user.isAdmin());
    }
}
