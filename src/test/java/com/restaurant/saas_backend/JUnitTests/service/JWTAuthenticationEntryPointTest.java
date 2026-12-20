package com.restaurant.saas_backend.JUnitTests.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.config.ErrorResponse;
import com.restaurant.saas_backend.security.JwtAuthenticationEntryPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class JWTAuthenticationEntryPointTest {

    private ObjectMapper objectMapper;
    private JwtAuthenticationEntryPoint entryPoint;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        entryPoint = new JwtAuthenticationEntryPoint(objectMapper);
    }

    @Test
    @DisplayName("Should return HTTP 401 and generic JSON ErrorResponse without leaking exception details")
    void commence_Returns401WithGenericJsonBody() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/admin/users");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AuthenticationException authException =
                new BadCredentialsException("Full authentication is required for EMP-104");

        entryPoint.commence(request, response, authException);

        assertEquals(MockHttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
        assertEquals(MediaType.APPLICATION_JSON_VALUE, response.getContentType());
        assertEquals(StandardCharsets.UTF_8.name(), response.getCharacterEncoding());
        assertEquals("Bearer", response.getHeader("WWW-Authenticate"));

        String body = response.getContentAsString(StandardCharsets.UTF_8);
        ErrorResponse parsed = objectMapper.readValue(body, ErrorResponse.class);
        assertEquals("Authentication required", parsed.message());
        assertFalse(body.contains("EMP-104"));
    }

    @Test
    @DisplayName("Should do nothing if response is already committed")
    void commence_SkipsWhenResponseCommitted() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/admin/users");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setCommitted(true);

        entryPoint.commence(request, response, new BadCredentialsException("Unauthorized"));

        assertEquals("", response.getContentAsString());
    }
}