package com.restaurant.saas_backend.config;

import java.time.LocalDateTime;

public record ErrorResponse(
        int status,
        String errorCode,
        String message,
        LocalDateTime timestamp
) {
    // Canonical convenience constructor: status + message
    public ErrorResponse(int status, String errorCode, String message) {
        this(status, errorCode, message, LocalDateTime.now());
    }

    // Convenience constructor for code + message (defaults status to 400 Bad Request)
    public ErrorResponse(String errorCode, String message) {
        this(400, errorCode, message, LocalDateTime.now());
    }

    // Simple constructor for message (defaults to ERROR code and 400 status)
    public ErrorResponse(String message) {
        this(400, "ERROR", message, LocalDateTime.now());
    }

}