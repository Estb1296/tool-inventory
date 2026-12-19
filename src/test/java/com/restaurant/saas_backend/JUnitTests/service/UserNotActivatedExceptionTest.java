package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.security.UserNotActivatedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.AuthenticationException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class UserNotActivatedExceptionTest {

    @Test
    @DisplayName("Tests UserNotActivatedException constructor and message inheritance")
    void testUserNotActivatedExceptionWithMessage() {
        String errorMessage = "User account disabled";
        UserNotActivatedException exception = new UserNotActivatedException(errorMessage);

        assertEquals(errorMessage, exception.getMessage());
        assertInstanceOf(AuthenticationException.class, exception);
    }
}