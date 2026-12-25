package com.restaurant.saas_backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.config.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

@Component
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationEntryPoint.class);

    private final ObjectMapper objectMapper;

    public JwtAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull AuthenticationException authException
    ) throws IOException {
        if (response.isCommitted()) {
            log.debug("Response already committed for unauthorized request on {} {}",
                    request.getMethod(), request.getRequestURI());
            return;
        }

        log.warn("Unauthorized request to {} {}", request.getMethod(), request.getRequestURI());

        HttpStatus unauthorized = HttpStatus.UNAUTHORIZED;
        ErrorResponse payload = new ErrorResponse(
                unauthorized.value(),
                "UNAUTHORIZED",
                "Authentication required",
                LocalDateTime.now()
        );
        response.setStatus(unauthorized.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("WWW-Authenticate", "Bearer");
        objectMapper.writeValue(response.getOutputStream(), payload);
    }
}