package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.exception.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CustomExceptionsTest {

    @Test
    @DisplayName("ApplicationException should preserve message and cause")
    void testApplicationException() {
        String msg = "Application level failure";
        Throwable cause = new RuntimeException("Core error");

        ApplicationException exMessageOnly = new ApplicationException(msg);
        assertEquals(msg, exMessageOnly.getMessage());

        ApplicationException exWithCause = new ApplicationException(msg, cause);
        assertEquals(msg, exWithCause.getMessage());
        assertEquals(cause, exWithCause.getCause());
    }

    @Test
    @DisplayName("DatabaseOperationException should preserve message and cause")
    void testDatabaseOperationException() {
        String msg = "Database query failed";
        Throwable cause = new RuntimeException("Connection timed out");

        DatabaseOperationException exMessageOnly = new DatabaseOperationException(msg);
        assertEquals(msg, exMessageOnly.getMessage());

        DatabaseOperationException exWithCause = new DatabaseOperationException(msg, cause);
        assertEquals(msg, exWithCause.getMessage());
        assertEquals(cause, exWithCause.getCause());
    }

    @Test
    @DisplayName("DuplicateResourceException should preserve message and cause")
    void testDuplicateResourceException() {
        String msg = "Resource already exists";
        Throwable cause = new RuntimeException("Unique constraint violation");

        DuplicateResourceException exMessageOnly = new DuplicateResourceException(msg);
        assertEquals(msg, exMessageOnly.getMessage());

        DuplicateResourceException exWithCause = new DuplicateResourceException(msg, cause);
        assertEquals(msg, exWithCause.getMessage());
        assertEquals(cause, exWithCause.getCause());
    }

    @Test
    @DisplayName("InvalidInputException should preserve message and cause")
    void testInvalidInputException() {
        String msg = "Invalid request payload";
        Throwable cause = new IllegalArgumentException("Field cannot be null");

        InvalidInputException exMessageOnly = new InvalidInputException(msg);
        assertEquals(msg, exMessageOnly.getMessage());

        InvalidInputException exWithCause = new InvalidInputException(msg, cause);
        assertEquals(msg, exWithCause.getMessage());
        assertEquals(cause, exWithCause.getCause());
    }

    @Test
    @DisplayName("ResourceNotFoundException should preserve message and cause")
    void testResourceNotFoundException() {
        String msg = "User not found";
        Throwable cause = new RuntimeException("ID 101 missing");

        ResourceNotFoundException exMessageOnly = new ResourceNotFoundException(msg);
        assertEquals(msg, exMessageOnly.getMessage());

        ResourceNotFoundException exWithCause = new ResourceNotFoundException(msg, cause);
        assertEquals(msg, exWithCause.getMessage());
        assertEquals(cause, exWithCause.getCause());
    }
}
