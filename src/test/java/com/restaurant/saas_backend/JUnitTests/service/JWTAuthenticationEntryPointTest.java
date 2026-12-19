package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.security.JwtAuthenticationEntryPoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JWTAuthenticationEntryPointTest {
    private final JwtAuthenticationEntryPoint entryPoint = new JwtAuthenticationEntryPoint();

    @Test
    @DisplayName("Should return HTTP 401 status on unauthenticated request entry point trigger")
    void commence_Returns401() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AuthenticationException authException = new BadCredentialsException("Full authentication is required");

        entryPoint.commence(request, response, authException);

        assertEquals(MockHttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
    }
}
