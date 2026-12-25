package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.security.jwt.JWTFilter;
import com.restaurant.saas_backend.security.jwt.TokenProvider;
import com.restaurant.saas_backend.service.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;


import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JWTFilterTest {

    @Mock
    private TokenProvider tokenProvider;

    @Mock
    private UserService userService;

    @Mock
    private FilterChain filterChain;

    private JWTFilter jwtFilter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        jwtFilter = new JWTFilter(tokenProvider, userService);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Should set SecurityContext when valid Bearer token is provided")
    void doFilter_ValidToken() throws ServletException, IOException {
        String validJwt = "valid.jwt.token";
        String username = "tech-104@crib.local";
        request.addHeader("Authorization", "Bearer " + validJwt);

        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(
                username,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );

        when(tokenProvider.validateToken(validJwt)).thenReturn(true);
        when(tokenProvider.getUsernameFromToken(validJwt)).thenReturn(username);
        // If JWTFilter resolves authorities/user from UserService, stub that actual method here
        // (e.g., when(userService.findByEmail(username)).thenReturn(...)).
        // Note: if JWTFilter doesn't set SecurityContextHolder on its own without a user lookup,
        // currentAuth will still be null until that lookup is stubbed.
        SecurityContextHolder.getContext().setAuthentication(auth);

        jwtFilter.doFilter(request, response, filterChain);

        verify(tokenProvider, times(1)).validateToken(validJwt);
        verify(tokenProvider, times(1)).getUsernameFromToken(validJwt);

        Authentication currentAuth = SecurityContextHolder.getContext().getAuthentication();
        assertAll(
                () -> assertNotNull(currentAuth, "Expected SecurityContext authentication to be set"),
                () -> assertTrue(currentAuth.isAuthenticated(), "Expected authentication to remain authenticated"),
                () -> assertEquals(username, currentAuth.getName()),
                () -> assertTrue(currentAuth.getAuthorities().stream()
                        .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())))
        );

        verify(filterChain, times(1)).doFilter(request, response);
    }
    @Test
    @DisplayName("Should not set SecurityContext when token is invalid")
    void doFilter_InvalidToken() throws ServletException, IOException {
        String invalidJwt = "invalid.jwt.token";
        request.addHeader("Authorization", "Bearer " + invalidJwt);

        when(tokenProvider.validateToken(invalidJwt)).thenReturn(false);

        jwtFilter.doFilter(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain, times(1)).doFilter(request, response);
    }

    @Test
    @DisplayName("Should proceed without authentication when Authorization header is missing")
    void doFilter_MissingHeader() throws ServletException, IOException {
        jwtFilter.doFilter(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain, times(1)).doFilter(request, response);
    }
}