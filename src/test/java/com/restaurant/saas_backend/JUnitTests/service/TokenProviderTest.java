package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.security.jwt.TokenProvider;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import javax.crypto.SecretKey;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TokenProviderTest {

    // Valid Base64-encoded 256-bit secret key for testing HMAC-SHA
    private static final String SECRET_BASE64 = "Y2hhbmdlbWVzZWNyZXRrZXlmb3J0ZXN0aW5ncHVycG9zZXNvbmx5MTIzNDU2Nzg5MA==";
    private static final long TOKEN_TIMEOUT_SECONDS = 3600; // 1 hour

    private TokenProvider tokenProvider;
    private SecretKey key;

    @BeforeEach
    void setUp() {
        tokenProvider = new TokenProvider(SECRET_BASE64, TOKEN_TIMEOUT_SECONDS);
        // Explicitly trigger Spring's bean initialization to set secret key
        tokenProvider.afterPropertiesSet();

        byte[] keyBytes = Decoders.BASE64.decode(SECRET_BASE64);
        this.key = Keys.hmacShaKeyFor(keyBytes);
    }

    @Test
    @DisplayName("Should generate valid token using Authentication object")
    void createToken_WithAuthentication_Success() {
        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User(
                        "admin@restaurant.com",
                        "",
                        Collections.singletonList(new SimpleGrantedAuthority("ROLE_Restaurant_ADMIN"))
                );
        Authentication authentication = new UsernamePasswordAuthenticationToken(principal, "", principal.getAuthorities());

        String token = tokenProvider.createToken(authentication, false);

        assertNotNull(token);
        assertTrue(tokenProvider.validateToken(token));
    }

    @Test
    @DisplayName("Should generate valid token with extended expiration when rememberMe is true")
    void createToken_RememberMe_Success() {
        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User(
                        "admin@restaurant.com",
                        "",
                        Collections.singletonList(new SimpleGrantedAuthority("ROLE_Restaurant_ADMIN"))
                );
        Authentication authentication = new UsernamePasswordAuthenticationToken(principal, "", principal.getAuthorities());

        String token = tokenProvider.createToken(authentication, true);

        assertNotNull(token);
        assertTrue(tokenProvider.validateToken(token));
    }

    @Test
    @DisplayName("Should generate valid token using custom User domain entity")
    void createToken_WithUserEntity_Success() {
        User user = new User();
        user.setEmail("owner@restaurant.com");
        user.setRole(Role.ROLE_RESTAURANT_ADMIN); // Make sure Role.ADMIN is valid in your domain model

        String token = tokenProvider.createToken(user);

        assertNotNull(token);
        assertTrue(tokenProvider.validateToken(token));

        Authentication auth = tokenProvider.getAuthentication(token);
        assertEquals("owner@restaurant.com", auth.getName());

        // Check authority name matching enum name directly
        boolean hasRole = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equalsIgnoreCase("ADMIN")
                        || a.getAuthority().equalsIgnoreCase("ROLE_Restaurant_ADMIN"));

        assertTrue(hasRole);
    }

    @Test
    @DisplayName("Should parse authentication and authorities correctly from token")
    void getAuthentication_Success() {
        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User(
                        "staff@restaurant.com",
                        "",
                        List.of(new SimpleGrantedAuthority("ROLE_STAFF"), new SimpleGrantedAuthority("ROLE_Restaurant_ADMIN"))
                );
        Authentication authentication = new UsernamePasswordAuthenticationToken(principal, "", principal.getAuthorities());

        String token = tokenProvider.createToken(authentication, false);
        Authentication parsedAuthentication = tokenProvider.getAuthentication(token);

        assertNotNull(parsedAuthentication);
        assertEquals("staff@restaurant.com", parsedAuthentication.getName());
        assertEquals(2, parsedAuthentication.getAuthorities().size());
    }

    @Test
    @DisplayName("Should parse authentication gracefully when authorities claim is empty")
    void getAuthentication_EmptyAuthorities() {
        String tokenWithoutAuthorities = Jwts.builder()
                .subject("empty@restaurant.com")
                .claim("auth", "")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(key)
                .compact();

        Authentication parsedAuthentication = tokenProvider.getAuthentication(tokenWithoutAuthorities);

        assertNotNull(parsedAuthentication);
        assertEquals("empty@restaurant.com", parsedAuthentication.getName());
        assertTrue(parsedAuthentication.getAuthorities().isEmpty());
    }

    @Test
    @DisplayName("Should fail validation when token is expired")
    void validateToken_ExpiredToken() {
        String expiredToken = Jwts.builder()
                .subject("expired@restaurant.com")
                .claim("auth", "ROLE_CUSTOMER")
                .issuedAt(new Date(System.currentTimeMillis() - 10000))
                .expiration(new Date(System.currentTimeMillis() - 1000))
                .signWith(key)
                .compact();

        assertFalse(tokenProvider.validateToken(expiredToken));
    }

    @Test
    @DisplayName("Should fail validation when token signature is invalid")
    void validateToken_InvalidSignature() {
        SecretKey wrongKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode("ZGlmZmVyZW50c2VjcmV0a2V5Zm9ydGVzdGluZ3B1cnBvc2Vzb25seTEyMzQ1Njc4OTA="));

        String tokenWithWrongSignature = Jwts.builder()
                .subject("user@restaurant.com")
                .claim("auth", "ROLE_CUSTOMER")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(wrongKey)
                .compact();

        assertFalse(tokenProvider.validateToken(tokenWithWrongSignature));
    }

    @Test
    @DisplayName("Should fail validation when token string is malformed")
    void validateToken_MalformedToken() {
        assertFalse(tokenProvider.validateToken("invalid.jwt.string"));
    }

    @Test
    @DisplayName("Should fail validation when token string is empty or null")
    void validateToken_EmptyOrNullToken() {
        assertFalse(tokenProvider.validateToken(""));
        assertFalse(tokenProvider.validateToken(null));
    }
}