package com.restaurant.saas_backend.security.jwt;

import com.restaurant.saas_backend.model.User;
import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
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

    private final Logger logger = LoggerFactory.getLogger(TokenProvider.class);

    private static final String AUTHORITIES_KEY = "auth";
    private static final String RESTAURANT_ID_KEY = "restaurantId";

    private final String secret;
    private final long tokenTimeout;

    private SecretKey key;

    public TokenProvider(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.token-timeout-seconds}") long tokenTimeoutSeconds) {
        this.secret = secret;
        this.tokenTimeout = tokenTimeoutSeconds * 1000;
    }

    @Override
    public void afterPropertiesSet() {
        byte[] keyBytes = Decoders.BASE64.decode(secret);
        this.key = Keys.hmacShaKeyFor(keyBytes);
    }

    public String createToken(Authentication authentication, boolean rememberMe) {
        return createTokenWithRestaurant(authentication, rememberMe, null);
    }

    public String createToken(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User object cannot be null");
        }

        String roleName = user.getRole() != null ? user.getRole().name() : "ROLE_CUSTOMER";
        String authorityString = roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName;

        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority(authorityString));
        Authentication auth = new UsernamePasswordAuthenticationToken(user.getEmail(), null, authorities);

        // Safe null handling for restaurantId (null for Super Admins)
        Long restaurantId = (user.getRestaurant() != null) ? user.getRestaurant().getId() : null;

        return createTokenWithRestaurant(auth, false, restaurantId);
    }

    private String createTokenWithRestaurant(Authentication authentication, boolean rememberMe, Long restaurantId) {
        // Ensure every authority is formatted as "ROLE_<NAME>"
        String authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(auth -> auth.startsWith("ROLE_") ? auth : "ROLE_" + auth)
                .collect(Collectors.joining(","));

        long now = System.currentTimeMillis();
        // 👈 Fixed missing multiplication operator (*)
        long expirationTime = rememberMe ? this.tokenTimeout * 24 : this.tokenTimeout;

        JwtBuilder builder = Jwts.builder()
                .subject(authentication.getName())
                .claim(AUTHORITIES_KEY, authorities)
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationTime))
                .signWith(key);

        if (restaurantId != null) {
            builder.claim(RESTAURANT_ID_KEY, restaurantId);
        }

        return builder.compact();
    }

    public Authentication getAuthentication(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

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

        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User(claims.getSubject(), "", authorities);

        return new UsernamePasswordAuthenticationToken(principal, token, authorities);
    }

    // 🚀 NEW: Helper method to extract restaurantId claim for multi-tenant filtering
    public Long getRestaurantId(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Object restaurantIdClaim = claims.get(RESTAURANT_ID_KEY);
            if (restaurantIdClaim != null) {
                return Long.valueOf(restaurantIdClaim.toString());
            }
        } catch (Exception e) {
            logger.error("Could not extract restaurant ID from token: {}", e.getMessage());
        }
        return null;
    }

    public boolean validateToken(String authToken) {
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(authToken);
            return true;
        } catch (SecurityException | MalformedJwtException e) {
            logger.info("Invalid JWT signature trace: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            logger.info("Expired JWT token trace: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            logger.info("Unsupported JWT token trace: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            logger.info("JWT token compact of handler are invalid trace: {}", e.getMessage());
        }
        return false;
    }
    public String getUsernameFromToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return claims.getSubject();
    }
}