package com.restaurant.saas_backend.JUnitTests.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

class JWTAuthenticationEntryPointTest {

    private ObjectMapper objectMapper;
    private JwtAuthenticationEntryPoint entryPoint;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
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
        MediaType contentType = MediaType.parseMediaType(response.getContentType());
        assertTrue(contentType.isCompatibleWith(MediaType.APPLICATION_JSON));
        assertEquals(StandardCharsets.UTF_8.name(), response.getCharacterEncoding());
        assertEquals("Bearer", response.getHeader("WWW-Authenticate"));

        String body = response.getContentAsString(StandardCharsets.UTF_8);
        ErrorResponse parsed = objectMapper.readValue(body, ErrorResponse.class);
        assertEquals(401, parsed.status());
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