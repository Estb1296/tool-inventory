package com.restaurant.saas_backend.security.jwt;

import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SecurityException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class TokenProvider implements InitializingBean {

    private static final Logger logger = LoggerFactory.getLogger(TokenProvider.class);

    private static final String AUTHORITIES_KEY = "auth";
    private static final String USER_ID_KEY = "uid";
    private static final String MFA_VERIFIED_KEY = "mfa";
    private static final int MIN_HMAC_KEY_BYTES = 32; // 256 bits minimum for HS256+

    private final String secret;
    private final long tokenTimeout;

    private SecretKey key;
    private JwtParser jwtParser;

    public TokenProvider(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.token-timeout-seconds}") long tokenTimeoutSeconds) {
        this.secret = secret;
        this.tokenTimeout = tokenTimeoutSeconds * 1000;
    }

    @Override
    public void afterPropertiesSet() {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("jwt.secret must be configured and non-blank");
        }
        if (tokenTimeout <= 0) {
            throw new IllegalStateException("jwt.token-timeout-seconds must be greater than 0");
        }

        final byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(secret.trim());
        } catch (DecodingException | IllegalArgumentException ex) {
            throw new IllegalStateException("jwt.secret must be valid Base64-encoded key material", ex);
        }

        if (keyBytes.length < MIN_HMAC_KEY_BYTES) {
            throw new IllegalStateException(
                    "jwt.secret decoded length is " + (keyBytes.length * 8)
                            + " bits; expected at least 256 bits (32 bytes)"
            );
        }

        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.jwtParser = Jwts.parser().verifyWith(this.key).build();
    }

    public String createToken(User user) {
        return createToken(user, false, true);
    }

    public String createToken(User user, boolean rememberMe, boolean mfaVerified) {
        if (user == null) {
            throw new IllegalArgumentException("User object cannot be null");
        }
        if (user.getEmployeeNumber() == null || user.getEmployeeNumber().isBlank()) {
            throw new IllegalArgumentException("User employeeNumber cannot be blank");
        }

        String employeeNumber = user.getEmployeeNumber().trim().toUpperCase(Locale.ROOT);
        Role role = user.getRole() != null ? user.getRole() : Role.ROLE_EMPLOYEE;
        String authorityString = role.name().startsWith("ROLE_") ? role.name() : "ROLE_" + role.name();

        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority(authorityString));
        Authentication auth = new UsernamePasswordAuthenticationToken(employeeNumber, null, authorities);

        return createTokenFromAuth(auth, user.getId(), rememberMe, mfaVerified);
    }

    private String createTokenFromAuth(Authentication authentication, Long userId, boolean rememberMe, boolean mfaVerified) {
        String authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(a -> a.startsWith("ROLE_") ? a : "ROLE_" + a)
                .collect(Collectors.joining(","));

        long now = System.currentTimeMillis();
        long expirationTime = rememberMe ? this.tokenTimeout * 24 : this.tokenTimeout;

        JwtBuilder builder = Jwts.builder()
                .subject(authentication.getName())
                .claim(AUTHORITIES_KEY, authorities)
                .claim(MFA_VERIFIED_KEY, mfaVerified)
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationTime))
                .signWith(key);

        if (userId != null) {
            builder.claim(USER_ID_KEY, userId);
        }

        return builder.compact();
    }

    public Authentication getAuthentication(String token) {
        Claims claims = parseClaims(token);
        String employeeNumber = claims.getSubject();
        if (employeeNumber == null || employeeNumber.isBlank()) {
            throw new JwtException("JWT subject (employeeNumber) is missing");
        }

        Object authoritiesClaim = claims.get(AUTHORITIES_KEY);
        Collection<? extends GrantedAuthority> authorities =
                (authoritiesClaim == null || authoritiesClaim.toString().trim().isEmpty())
                        ? Collections.emptyList()
                        : Arrays.stream(authoritiesClaim.toString().split(","))
                        .map(String::trim)
                        .filter(auth -> !auth.isEmpty())
                        .map(auth -> auth.startsWith("ROLE_") ? auth : "ROLE_" + auth)
                        .map(SimpleGrantedAuthority::new)
                        .collect(Collectors.toList());

        // Principal username is employeeNumber so authentication.getName() matches AdminUserController checks.
        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User(employeeNumber, "", authorities);

        return new UsernamePasswordAuthenticationToken(principal, token, authorities);
    }

    public boolean validateToken(String authToken) {
        if (authToken == null || authToken.isBlank()) {
            return false;
        }
        try {
            Claims claims = parseClaims(authToken);
            return claims.getSubject() != null && !claims.getSubject().isBlank();
        } catch (SecurityException | MalformedJwtException e) {
            logger.info("Invalid JWT signature trace: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            logger.info("Expired JWT token trace: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            logger.info("Unsupported JWT token trace: {}", e.getMessage());
        } catch (IllegalArgumentException | JwtException e) {
            logger.info("JWT token compact or claims invalid trace: {}", e.getMessage());
        }
        return false;
    }

    public String getUsernameFromToken(String token) {
        return parseClaims(token).getSubject();
    }

    public boolean isMfaVerified(String token) {
        try {
            Boolean mfa = parseClaims(token).get(MFA_VERIFIED_KEY, Boolean.class);
            return Boolean.TRUE.equals(mfa);
        } catch (Exception e) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        if (jwtParser == null) {
            throw new IllegalStateException("TokenProvider has not been initialized");
        }
        return jwtParser.parseSignedClaims(token).getPayload();
    }
}