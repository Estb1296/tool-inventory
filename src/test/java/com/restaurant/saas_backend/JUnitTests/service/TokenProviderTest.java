package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.security.jwt.TokenProvider;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class TokenProviderTest {

    private String base64Secret;
    private TokenProvider tokenProvider;

    @BeforeEach
    void setUp() throws Exception {
        byte[] rawKey = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
                .getBytes(StandardCharsets.UTF_8);
        base64Secret = Base64.getEncoder().encodeToString(rawKey);
        tokenProvider = new TokenProvider(base64Secret, 900L);
        tokenProvider.afterPropertiesSet();
    }

    @Test
    void afterPropertiesSet_rejectsInvalidBase64OrShortKey() {
        TokenProvider badBase64 = new TokenProvider("not-valid-base64!!!", 900L);
        assertThrows(IllegalStateException.class, badBase64::afterPropertiesSet);

        String shortKey = Base64.getEncoder().encodeToString("too-short".getBytes(StandardCharsets.UTF_8));
        TokenProvider tooShort = new TokenProvider(shortKey, 900L);
        assertThrows(IllegalStateException.class, tooShort::afterPropertiesSet);
    }

    @Test
    void createToken_setsEmployeeNumberSubjectRoleAndMfaFlag() {
        User admin = new User();
        admin.setId(7L);
        admin.setEmployeeNumber("emp-104");
        admin.setRole(Role.ROLE_ADMIN);

        String token = tokenProvider.createToken(admin, false, true);

        assertTrue(tokenProvider.validateToken(token));
        assertEquals("EMP-104", tokenProvider.getUsernameFromToken(token));
        assertTrue(tokenProvider.isMfaVerified(token));

        Authentication auth = tokenProvider.getAuthentication(token);
        assertEquals("EMP-104", auth.getName());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }

    @Test
    void createToken_defaultsToEmployeeRoleAndRespectsUnverifiedMfa() {
        User tech = new User();
        tech.setId(12L);
        tech.setEmployeeNumber("E209");
        tech.setRole(Role.ROLE_EMPLOYEE);

        String token = tokenProvider.createToken(tech, false, false);

        assertTrue(tokenProvider.validateToken(token));
        assertFalse(tokenProvider.isMfaVerified(token));
        assertTrue(tokenProvider.getAuthentication(token).getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_EMPLOYEE")));
    }

    @Test
    void validateToken_rejectsExpiredAndTamperedTokens() {
        SecretKey signingKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(base64Secret));
        Date past = new Date(System.currentTimeMillis() - 60_000L);

        String expired = Jwts.builder()
                .subject("E100")
                .claim("auth", "ROLE_EMPLOYEE")
                .expiration(past)
                .signWith(signingKey)
                .compact();

        assertFalse(tokenProvider.validateToken(expired));
        assertFalse(tokenProvider.validateToken("header.payload.badsignature"));
        assertFalse(tokenProvider.validateToken(null));
    }
}