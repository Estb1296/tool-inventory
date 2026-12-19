package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.security.JwtAccessDeniedHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
class JWTAccessDeniedHandlerTest {
    private final JwtAccessDeniedHandler accessDeniedHandler = new JwtAccessDeniedHandler();

    @Test
    @DisplayName("Should return HTTP 403 status on forbidden access attempt")
    void handle_Returns403() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AccessDeniedException accessDeniedException = new AccessDeniedException("Access Denied");

        accessDeniedHandler.handle(request, response, accessDeniedException);

        assertEquals(MockHttpServletResponse.SC_FORBIDDEN, response.getStatus());
    }
}
