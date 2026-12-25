package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.config.ErrorResponse;
import com.restaurant.saas_backend.config.GlobalExceptionHandler;
import com.restaurant.saas_backend.exception.ConflictException;
import com.restaurant.saas_backend.exception.DuplicateResourceException;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler globalExceptionHandler;

    @BeforeEach
    void setUp() {
        globalExceptionHandler = new GlobalExceptionHandler();
    }

    @Test
    @DisplayName("Should handle InvalidInputException and return 400 BAD_REQUEST")
    void handleInvalidInput_ReturnsBadRequest() {
        InvalidInputException ex = new InvalidInputException("Invalid badge number format");

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleInvalidInput(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(HttpStatus.BAD_REQUEST.value(), body.status());
        assertEquals("INVALID_INPUT", body.errorCode());
        assertEquals("Invalid badge number format", body.message());
        assertNotNull(body.timestamp());
    }

    @Test
    @DisplayName("Should handle ResourceNotFoundException and return 404 NOT_FOUND")
    void handleNotFound_ReturnsNotFound() {
        ResourceNotFoundException ex = new ResourceNotFoundException("Tool not found");

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleNotFound(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());

        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(HttpStatus.NOT_FOUND.value(), body.status());
        assertEquals("Tool not found", body.message());
        assertNotNull(body.timestamp());
    }

    @Test
    @DisplayName("Should handle DuplicateResourceException and return 409 CONFLICT")
    void handleDuplicate_ReturnsConflict() {
        DuplicateResourceException ex = new DuplicateResourceException("Location code already exists");

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleDuplicate(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());

        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(HttpStatus.CONFLICT.value(), body.status());
        assertEquals("DUPLICATE_RESOURCE", body.errorCode());
        assertEquals("Location code already exists", body.message());
        assertNotNull(body.timestamp());
    }

    @Test
    @DisplayName("Should handle DataAccessException and return 500 INTERNAL_SERVER_ERROR")
    void handleDataAccess_ReturnsInternalServerError() {
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleDataAccess();

        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());

        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR.value(), body.status());
        assertEquals("DATABASE_ERROR", body.errorCode());
        assertEquals("An unexpected error occurred while accessing the database", body.message());
        assertNotNull(body.timestamp());
    }

    @Test
    @DisplayName("Should handle ConflictException and return 409 CONFLICT")
    void handleConflict_ReturnsConflict() {
        ConflictException ex = new ConflictException("Wrong shelf: expected A-01-B, scanned B-02-A");

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleConflict(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());

        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(HttpStatus.CONFLICT.value(), body.status());
        assertEquals("CONFLICT", body.errorCode());
        assertEquals("Wrong shelf: expected A-01-B, scanned B-02-A", body.message());
        assertNotNull(body.timestamp());
    }

    @Test
    @DisplayName("Should handle IllegalStateException and return 409 CONFLICT with INVALID_STATE")
    void handleIllegalState_ReturnsConflict() {
        IllegalStateException ex = new IllegalStateException("Tool is not available for check-out: CHECKED_OUT");

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleIllegalState(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());

        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(HttpStatus.CONFLICT.value(), body.status());
        assertEquals("INVALID_STATE", body.errorCode());
        assertEquals("Tool is not available for check-out: CHECKED_OUT", body.message());
        assertNotNull(body.timestamp());
    }

    @Test
    @DisplayName("Should handle DataIntegrityViolationException and return 409 CONFLICT with DUPLICATE_EVENT")
    void handleDataIntegrity_ReturnsConflict() {
        DataIntegrityViolationException ex =
                new DataIntegrityViolationException("duplicate key value violates unique constraint");

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleDataIntegrity(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());

        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(HttpStatus.CONFLICT.value(), body.status());
        assertEquals("DUPLICATE_EVENT", body.errorCode());
        assertEquals("Duplicate or conflicting transaction", body.message());
        assertNotNull(body.timestamp());
    }
}