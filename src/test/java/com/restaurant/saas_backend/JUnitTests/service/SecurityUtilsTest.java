package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.security.CustomUserDetailsService;
import com.restaurant.saas_backend.security.SecurityUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

import java.lang.reflect.Constructor;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SecurityUtilsTest {

    @Mock
    private SecurityContext securityContext;

    @Mock
    private Authentication authentication;

    @Mock
    private UserDetails userDetails;

    @Mock
    private CustomUserDetailsService.CustomUserDetails customUserDetails;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.setContext(securityContext);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Private constructor reflection test for 100% code coverage")
    void testPrivateConstructor() throws Exception {
        Constructor<SecurityUtils> constructor = SecurityUtils.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        SecurityUtils instance = constructor.newInstance();
        assertNotNull(instance);
    }

    // ==========================================
    // getCurrentUsername() TESTS
    // ==========================================

    @Nested
    @DisplayName("getCurrentUsername Tests")
    class GetCurrentUsernameTests {

        @Test
        @DisplayName("Returns empty Optional when SecurityContext has null Authentication")
        void getCurrentUsername_NullAuthentication_ReturnsEmpty() {
            when(securityContext.getAuthentication()).thenReturn(null);

            Optional<String> result = SecurityUtils.getCurrentUsername();

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("Returns username when Principal is an instance of UserDetails")
        void getCurrentUsername_UserDetailsPrincipal_ReturnsUsername() {
            when(securityContext.getAuthentication()).thenReturn(authentication);
            when(authentication.getPrincipal()).thenReturn(userDetails);
            when(userDetails.getUsername()).thenReturn("user@restaurant.com");

            Optional<String> result = SecurityUtils.getCurrentUsername();

            assertTrue(result.isPresent());
            assertEquals("user@restaurant.com", result.get());
        }

        @Test
        @DisplayName("Returns string when Principal is an instance of String")
        void getCurrentUsername_StringPrincipal_ReturnsUsername() {
            when(securityContext.getAuthentication()).thenReturn(authentication);
            when(authentication.getPrincipal()).thenReturn("admin@restaurant.com");

            Optional<String> result = SecurityUtils.getCurrentUsername();

            assertTrue(result.isPresent());
            assertEquals("admin@restaurant.com", result.get());
        }

        @Test
        @DisplayName("Returns empty Optional when Principal is an unrecognized type")
        void getCurrentUsername_UnknownPrincipalType_ReturnsEmpty() {
            when(securityContext.getAuthentication()).thenReturn(authentication);
            when(authentication.getPrincipal()).thenReturn(new Object());

            Optional<String> result = SecurityUtils.getCurrentUsername();

            assertTrue(result.isEmpty());
        }
    }

    // ==========================================
    // getCurrentUserRestaurantId() TESTS
    // ==========================================

    @Nested
    @DisplayName("getCurrentUserRestaurantId Tests")
    class GetCurrentUserRestaurantIdTests {

        @Test
        @DisplayName("Returns empty Optional when SecurityContext has null Authentication")
        void getCurrentUserRestaurantId_NullAuthentication_ReturnsEmpty() {
            when(securityContext.getAuthentication()).thenReturn(null);

            Optional<Long> result = SecurityUtils.getCurrentUserRestaurantId();

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("Returns empty Optional when Authentication is present but not authenticated")
        void getCurrentUserRestaurantId_NotAuthenticated_ReturnsEmpty() {
            when(securityContext.getAuthentication()).thenReturn(authentication);
            when(authentication.isAuthenticated()).thenReturn(false);

            Optional<Long> result = SecurityUtils.getCurrentUserRestaurantId();

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("Returns restaurant ID when Principal is CustomUserDetails with non-null ID")
        void getCurrentUserRestaurantId_CustomUserDetails_ReturnsRestaurantId() {
            when(securityContext.getAuthentication()).thenReturn(authentication);
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getPrincipal()).thenReturn(customUserDetails);
            when(customUserDetails.getRestaurantId()).thenReturn(42L);

            Optional<Long> result = SecurityUtils.getCurrentUserRestaurantId();

            assertTrue(result.isPresent());
            assertEquals(42L, result.get());
        }

        @Test
        @DisplayName("Returns empty Optional when CustomUserDetails returns null restaurant ID")
        void getCurrentUserRestaurantId_CustomUserDetailsNullId_ReturnsEmpty() {
            when(securityContext.getAuthentication()).thenReturn(authentication);
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getPrincipal()).thenReturn(customUserDetails);
            when(customUserDetails.getRestaurantId()).thenReturn(null);

            Optional<Long> result = SecurityUtils.getCurrentUserRestaurantId();

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("Returns empty Optional when Principal is standard UserDetails and not CustomUserDetails")
        void getCurrentUserRestaurantId_StandardUserDetails_ReturnsEmpty() {
            when(securityContext.getAuthentication()).thenReturn(authentication);
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getPrincipal()).thenReturn(userDetails);

            Optional<Long> result = SecurityUtils.getCurrentUserRestaurantId();

            assertTrue(result.isEmpty());
        }
    }
}