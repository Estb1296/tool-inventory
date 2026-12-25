package com.restaurant.saas_backend.JUnitTests.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.restaurant.saas_backend.config.ErrorResponse;
import com.restaurant.saas_backend.security.JwtAccessDeniedHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JWTAccessDeniedHandlerTest {

    private ObjectMapper objectMapper;
    private JwtAccessDeniedHandler accessDeniedHandler;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        accessDeniedHandler = new JwtAccessDeniedHandler(objectMapper);
    }

    @Test
    @DisplayName("Should return HTTP 403 and generic JSON ErrorResponse without leaking exception details")
    void handle_Returns403WithGenericJsonBody() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/admin/users");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AccessDeniedException accessDeniedException =
                new AccessDeniedException("User EMP-104 lacks ADMIN authority for crib station 99");

        accessDeniedHandler.handle(request, response, accessDeniedException);

        assertEquals(MockHttpServletResponse.SC_FORBIDDEN, response.getStatus());
        MediaType contentType = MediaType.parseMediaType(response.getContentType());
        assertTrue(contentType.isCompatibleWith(MediaType.APPLICATION_JSON));
        assertEquals(StandardCharsets.UTF_8.name(), response.getCharacterEncoding());

        String body = response.getContentAsString(StandardCharsets.UTF_8);
        ErrorResponse parsed = objectMapper.readValue(body, ErrorResponse.class);
        assertEquals("Access denied", parsed.message());
        assertFalse(body.contains("EMP-104"));
        assertFalse(body.contains("station 99"));
    }

    @Test
    @DisplayName("Should do nothing if response is already committed")
    void handle_SkipsWhenResponseCommitted() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/admin/users");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setCommitted(true);

        accessDeniedHandler.handle(request, response, new AccessDeniedException("Forbidden"));

        assertEquals("", response.getContentAsString());
    }
}