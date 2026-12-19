package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.UserModelDetailsService;
import com.restaurant.saas_backend.security.UserNotActivatedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserModelDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserModelDetailsService userModelDetailsService;

    private User mockUser;

    @BeforeEach
    void setUp() {
        mockUser = new User();
        mockUser.setEmail("owner@burgerhub.com");
        mockUser.setPasswordHash("$2a$10$hashedPasswordValue");
        mockUser.setActivated(true);
    }

    @Nested
    @DisplayName("loadUserByUsername Tests")
    class LoadUserByUsernameTests {

        @Test
        @DisplayName("Successfully loads activated user and maps ROLE_USER authority")
        void loadUserByUsername_ActivatedUser_ReturnsUserDetails() {
            when(userRepository.findByEmail("owner@burgerhub.com"))
                    .thenReturn(Optional.of(mockUser));

            UserDetails userDetails = userModelDetailsService.loadUserByUsername("OWNER@BURGERHUB.COM");

            assertNotNull(userDetails);
            assertEquals("owner@burgerhub.com", userDetails.getUsername());
            assertEquals("$2a$10$hashedPasswordValue", userDetails.getPassword());
            assertEquals(1, userDetails.getAuthorities().size());

            GrantedAuthority authority = userDetails.getAuthorities().iterator().next();
            assertEquals("ROLE_USER", authority.getAuthority());

            verify(userRepository).findByEmail("owner@burgerhub.com");
        }

        @Test
        @DisplayName("Throws UsernameNotFoundException when user email does not exist in database")
        void loadUserByUsername_UserNotFound_ThrowsException() {
            when(userRepository.findByEmail("missing@burgerhub.com"))
                    .thenReturn(Optional.empty());

            UsernameNotFoundException exception = assertThrows(
                    UsernameNotFoundException.class,
                    () -> userModelDetailsService.loadUserByUsername("missing@burgerhub.com")
            );

            assertTrue(exception.getMessage().contains("User with email missing@burgerhub.com was not found"));
            verify(userRepository).findByEmail("missing@burgerhub.com");
        }

        @Test
        @DisplayName("Throws UserNotActivatedException when user exists but is not activated")
        void loadUserByUsername_UserNotActivated_ThrowsException() {
            mockUser.setActivated(false);
            when(userRepository.findByEmail("owner@burgerhub.com"))
                    .thenReturn(Optional.of(mockUser));

            UserNotActivatedException exception = assertThrows(
                    UserNotActivatedException.class,
                    () -> userModelDetailsService.loadUserByUsername("owner@burgerhub.com")
            );

            assertTrue(exception.getMessage().contains("User owner@burgerhub.com was not activated"));
            verify(userRepository).findByEmail("owner@burgerhub.com");
        }
    }
    @Test
    @DisplayName("Throws UsernameNotFoundException when username is empty string")
    void loadUserByUsername_EmptyUsername_ThrowsException() {
        when(userRepository.findByEmail(""))
                .thenReturn(Optional.empty());

        assertThrows(
                UsernameNotFoundException.class,
                () -> userModelDetailsService.loadUserByUsername("")
        );
    }
}
