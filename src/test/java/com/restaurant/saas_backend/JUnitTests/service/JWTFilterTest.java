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
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JWTFilterTest {

    @Mock
    private TokenProvider tokenProvider;

    @Mock
    private FilterChain filterChain;

    private JWTFilter jwtFilter;
    private final UserService userService;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    JWTFilterTest(UserService userService) {
        this.userService = userService;
    }

    @BeforeEach
    void setUp() {
        jwtFilter = new JWTFilter(tokenProvider,userService);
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
        request.addHeader("Authorization", "Bearer " + validJwt);

        Authentication auth = new UsernamePasswordAuthenticationToken(
                "user@restaurant.com", "", Collections.singletonList(new SimpleGrantedAuthority("ROLE_Restaurant_ADMIN")));

        when(tokenProvider.validateToken(validJwt)).thenReturn(true);
        when(tokenProvider.getAuthentication(validJwt)).thenReturn(auth);

        jwtFilter.doFilter(request, response, filterChain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals("user@restaurant.com", SecurityContextHolder.getContext().getAuthentication().getName());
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
