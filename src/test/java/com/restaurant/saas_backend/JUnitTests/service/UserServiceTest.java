package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.dto.CreateEmployeeRequest;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.service.RestaurantService;
import com.restaurant.saas_backend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RestaurantService restaurantService;

    @Mock
    private RestaurantRepository restaurantRepository;

    @InjectMocks
    private UserService userService;

    private Restaurant mockRestaurant;
    private User mockUser;

    @BeforeEach
    void setUp() {
        mockRestaurant = new Restaurant();
        mockRestaurant.setId(1L);

        mockUser = new User();
        mockUser.setId(10L);
        mockUser.setEmail("john@example.com");
        mockUser.setPasswordHash("hashed_password_123");
        mockUser.setRestaurant(mockRestaurant);
    }

    // ==========================================
    // GET USERS TESTS
    // ==========================================

    @Nested
    @DisplayName("Fetch User Operations")
    class FetchUserTests {

        @Test
        @DisplayName("getAllByRestaurant - Success")
        void getAllByRestaurant_Success() {
            when(userRepository.findByRestaurantId(1L)).thenReturn(List.of(mockUser));

            List<User> users = userService.getAllByRestaurant(1L);

            assertEquals(1, users.size());
            assertEquals("john@example.com", users.getFirst().getEmail());
            verify(userRepository).findByRestaurantId(1L);
        }

        @Test
        @DisplayName("getAllByRestaurant - Throws InvalidInputException on invalid ID")
        void getAllByRestaurant_InvalidId_ThrowsException() {
            assertThrows(InvalidInputException.class, () -> userService.getAllByRestaurant(0L));
            assertThrows(InvalidInputException.class, () -> userService.getAllByRestaurant(null));
        }

        @Test
        @DisplayName("getUserById - Success")
        void getUserById_Success() {
            when(userRepository.findById(10L)).thenReturn(Optional.of(mockUser));

            User foundUser = userService.getUserById(10L);

            assertNotNull(foundUser);
            assertEquals(10L, foundUser.getId());
        }

        @Test
        @DisplayName("getUserById - Throws InvalidInputException on non-positive or null ID")
        void getUserById_InvalidId_ThrowsException() {
            assertThrows(InvalidInputException.class, () -> userService.getUserById(0L));
            assertThrows(InvalidInputException.class, () -> userService.getUserById(null));
        }

        @Test
        @DisplayName("getUserById - Throws ResourceNotFoundException when user missing")
        void getUserById_NotFound_ThrowsException() {
            when(userRepository.findById(99L)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(99L));
        }

        @Test
        @DisplayName("getUserByEmail (Tenant Specific) - Normalizes input and returns user")
        void getUserByEmail_TenantSpecific_Success() {
            when(userRepository.findByRestaurantIdAndEmail(1L, "john@example.com"))
                    .thenReturn(Optional.of(mockUser));

            User foundUser = userService.getUserByEmail(1L, "  JOHN@EXAMPLE.COM  ");

            assertNotNull(foundUser);
            verify(userRepository).findByRestaurantIdAndEmail(1L, "john@example.com");
        }

        @Test
        @DisplayName("getUserByEmail (Tenant Specific) - Throws InvalidInputException on invalid inputs")
        void getUserByEmail_TenantSpecific_InvalidInputs_ThrowsException() {
            assertThrows(InvalidInputException.class, () -> userService.getUserByEmail(null, "john@example.com"));
            assertThrows(InvalidInputException.class, () -> userService.getUserByEmail(1L, "   "));
        }

        @Test
        @DisplayName("getUserByEmail (Global) - Normalizes email and retrieves user")
        void getUserByEmail_Global_Success() {
            when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(mockUser));

            User foundUser = userService.getUserByEmail("  JOHN@EXAMPLE.COM ");

            assertNotNull(foundUser);
            assertEquals("john@example.com", foundUser.getEmail());
            verify(userRepository).findByEmail("john@example.com");
        }

        @Test
        @DisplayName("getUserByEmail (Global) - Throws InvalidInputException on blank email")
        void getUserByEmail_Global_BlankEmail_ThrowsException() {
            assertThrows(InvalidInputException.class, () -> userService.getUserByEmail("   "));
            assertThrows(InvalidInputException.class, () -> userService.getUserByEmail(null));
        }

        @Test
        @DisplayName("exists - Returns true when user exists, false when missing or inputs null")
        void exists_Validations() {
            when(userRepository.existsByRestaurantIdAndEmail(1L, "john@example.com")).thenReturn(true);

            assertTrue(userService.existsByEmail("  JOHN@EXAMPLE.COM "));
            assertFalse(userService.existsByEmail("john@example.com"));
            assertFalse(userService.existsByEmail(null));
        }
        @Test
        @DisplayName("getUserByEmail (Tenant Specific) - Throws ResourceNotFoundException when user not found")
        void getUserByEmail_TenantSpecific_NotFound_ThrowsException() {
            when(userRepository.findByRestaurantIdAndEmail(1L, "missing@example.com"))
                    .thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> userService.getUserByEmail(1L, "missing@example.com"));
        }

        @Test
        @DisplayName("getUserByEmail (Global) - Throws ResourceNotFoundException when user not found")
        void getUserByEmail_Global_NotFound_ThrowsException() {
            when(userRepository.findByEmail("missing@example.com"))
                    .thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> userService.getUserByEmail("missing@example.com"));
        }
    }

    // ==========================================
    // CREATE / REGISTER USER TESTS
    // ==========================================

    @Nested
    @DisplayName("Create User Operations")
    class CreateUserTests {

        @Test
        @DisplayName("createUser - Success (Hashes password and saves)")
        void createUser_Success() {
            User newUser = new User();
            newUser.setEmail("  NEWUSER@EXAMPLE.COM ");
            newUser.setPasswordHash("rawPassword123");
            newUser.setRestaurant(mockRestaurant);

            when(userRepository.existsByRestaurantIdAndEmail(1L, "newuser@example.com")).thenReturn(false);
            when(passwordEncoder.encode("rawPassword123")).thenReturn("encodedPasswordSecret");
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            User createdUser = userService.createUser(newUser);

            assertEquals("newuser@example.com", createdUser.getEmail());
            assertEquals("encodedPasswordSecret", createdUser.getPasswordHash());
            verify(passwordEncoder).encode("rawPassword123");
            verify(userRepository).save(newUser);
        }

        @Test
        @DisplayName("createUser - Throws InvalidInputException when user or restaurant is null")
        void createUser_NoRestaurant_ThrowsException() {
            User invalidUser = new User();
            invalidUser.setEmail("test@test.com");

            assertThrows(InvalidInputException.class, () -> userService.createUser(null));
            assertThrows(InvalidInputException.class, () -> userService.createUser(invalidUser));
        }

        @Test
        @DisplayName("createUser - Throws InvalidInputException when user already exists")
        void createUser_DuplicateUser_ThrowsException() {
            when(userRepository.existsByRestaurantIdAndEmail(1L, "john@example.com")).thenReturn(true);

            assertThrows(InvalidInputException.class, () -> userService.createUser(mockUser));
            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("createEmployeeForCurrentTenant - Success")
        void createEmployeeForCurrentTenant_Success() {
            CreateEmployeeRequest request = new CreateEmployeeRequest();
            request.setEmail(" employee@bistro.com ");
            request.setPassword("securePass123");
            request.setFirstName(" Jane ");
            request.setLastName(" Doe ");
            request.setPhone(" 555-0123 ");

            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(1L);
            when(restaurantRepository.findById(1L)).thenReturn(Optional.of(mockRestaurant));
            when(userRepository.existsByEmail("employee@bistro.com")).thenReturn(false);
            when(passwordEncoder.encode("securePass123")).thenReturn("encodedSecret");
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            User createdEmployee = userService.createEmployeeForCurrentTenant(request);

            assertNotNull(createdEmployee);
            assertEquals("employee@bistro.com", createdEmployee.getEmail());
            assertEquals("Jane", createdEmployee.getFirstName());
            assertEquals("Doe", createdEmployee.getLastName());
            assertEquals("555-0123", createdEmployee.getPhone());
            assertEquals(Role.ROLE_STAFF, createdEmployee.getRole());
            assertTrue(createdEmployee.isActivated());
            assertEquals(mockRestaurant, createdEmployee.getRestaurant());
            verify(userRepository).save(any(User.class));
        }

        @Test
        @DisplayName("createEmployeeForCurrentTenant - Throws InvalidInputException on duplicate email")
        void createEmployeeForCurrentTenant_DuplicateEmail_ThrowsException() {
            CreateEmployeeRequest request = new CreateEmployeeRequest();
            request.setEmail("john@example.com");

            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(1L);
            when(restaurantRepository.findById(1L)).thenReturn(Optional.of(mockRestaurant));
            when(userRepository.existsByEmail("john@example.com")).thenReturn(true);

            assertThrows(InvalidInputException.class,
                    () -> userService.createEmployeeForCurrentTenant(request));
            verify(userRepository, never()).save(any());
        }
        @Test
        @DisplayName("createEmployeeForCurrentTenant - Success with null phone")
        void createEmployeeForCurrentTenant_NullPhone_Success() {
            CreateEmployeeRequest request = new CreateEmployeeRequest();
            request.setEmail("employee2@bistro.com");
            request.setPassword("securePass123");
            request.setFirstName("Jane");
            request.setLastName("Doe");
            request.setPhone(null); // Explicitly null phone to hit ternary false path

            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(1L);
            when(restaurantRepository.findById(1L)).thenReturn(Optional.of(mockRestaurant));
            when(userRepository.existsByEmail("employee2@bistro.com")).thenReturn(false);
            when(passwordEncoder.encode("securePass123")).thenReturn("encodedSecret");
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            User createdEmployee = userService.createEmployeeForCurrentTenant(request);

            assertNotNull(createdEmployee);
            assertNull(createdEmployee.getPhone());
            verify(userRepository).save(any(User.class));
        }

        @Test
        @DisplayName("createEmployeeForCurrentTenant - Throws ResourceNotFoundException when restaurant missing")
        void createEmployeeForCurrentTenant_RestaurantNotFound_ThrowsException() {
            CreateEmployeeRequest request = new CreateEmployeeRequest();
            request.setEmail("employee@bistro.com");

            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(1L);
            when(restaurantRepository.findById(1L)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> userService.createEmployeeForCurrentTenant(request));
            verify(userRepository, never()).save(any());
        }
    }

    // ==========================================
    // AUTHENTICATION & PASSWORD TESTS
    // ==========================================

    @Nested
    @DisplayName("Authentication Operations")
    class AuthenticationTests {

        @Test
        @DisplayName("authenticate - Success")
        void authenticate_Success() {
            when(userRepository.findByRestaurantIdAndEmail(1L, "john@example.com"))
                    .thenReturn(Optional.of(mockUser));
            when(passwordEncoder.matches("rawPass", "hashed_password_123")).thenReturn(true);

            User authenticatedUser = userService.authenticate(1L, "john@example.com", "rawPass");

            assertNotNull(authenticatedUser);
            assertEquals(10L, authenticatedUser.getId());
        }

        @Test
        @DisplayName("authenticate - Wrong password returns null")
        void authenticate_WrongPassword_ReturnsNull() {
            when(userRepository.findByRestaurantIdAndEmail(1L, "john@example.com"))
                    .thenReturn(Optional.of(mockUser));
            when(passwordEncoder.matches("wrongPass", "hashed_password_123")).thenReturn(false);

            User authenticatedUser = userService.authenticate(1L, "john@example.com", "wrongPass");

            assertNull(authenticatedUser);
        }

        @Test
        @DisplayName("authenticate - User not found returns null without rethrowing exception")
        void authenticate_UserNotFound_ReturnsNull() {
            when(userRepository.findByRestaurantIdAndEmail(1L, "unknown@example.com"))
                    .thenReturn(Optional.empty());

            User result = userService.authenticate(1L, "unknown@example.com", "password");

            assertNull(result);
        }

        @Test
        @DisplayName("verifyPassword - Delegates to PasswordEncoder")
        void verifyPassword_DelegatesToEncoder() {
            when(passwordEncoder.matches("raw", "hash")).thenReturn(true);

            boolean isValid = userService.verifyPassword("raw", "hash");

            assertTrue(isValid);
            verify(passwordEncoder).matches("raw", "hash");
        }
    }

    // ==========================================
    // UPDATE & DELETE TESTS
    // ==========================================

    @Nested
    @DisplayName("Update and Delete Operations")
    class UpdateDeleteTests {

        @Test
        @DisplayName("updateUser - Keeps existing password hash when new password is null or empty")
        void updateUser_KeepPassword_Success() {
            when(userRepository.findById(10L)).thenReturn(Optional.of(mockUser));

            User updatePayload = new User();
            updatePayload.setId(10L);
            updatePayload.setEmail("john@example.com");
            updatePayload.setPasswordHash(""); // empty password field

            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            User updated = userService.updateUser(updatePayload);

            assertEquals("hashed_password_123", updated.getPasswordHash());
            verify(passwordEncoder, never()).encode(anyString());
        }

        @Test
        @DisplayName("updateUser - Encodes new password when changed")
        void updateUser_NewPassword_EncodesAndSaves() {
            when(userRepository.findById(10L)).thenReturn(Optional.of(mockUser));

            User updatePayload = new User();
            updatePayload.setId(10L);
            updatePayload.setPasswordHash("brandNewRawPassword");

            when(passwordEncoder.encode("brandNewRawPassword")).thenReturn("newHashedPassword");
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            User updated = userService.updateUser(updatePayload);

            assertEquals("newHashedPassword", updated.getPasswordHash());
            verify(passwordEncoder).encode("brandNewRawPassword");
        }

        @Test
        @DisplayName("updateUser - Throws InvalidInputException when user ID is null")
        void updateUser_NullId_ThrowsException() {
            User updatePayload = new User();

            assertThrows(InvalidInputException.class, () -> userService.updateUser(updatePayload));
        }

        @Test
        @DisplayName("deleteUser - Success")
        void deleteUser_Success() {
            when(userRepository.findById(10L)).thenReturn(Optional.of(mockUser));

            userService.deleteUser(10L);

            verify(userRepository).delete(mockUser);
        }
    }
    @Test
    @DisplayName("updateUser - Keeps existing password when password field is null")
    void updateUser_NullPassword_KeepsExistingPassword() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(mockUser));

        User updatePayload = new User();
        updatePayload.setId(10L);
        updatePayload.setEmail("john@example.com");
        updatePayload.setPasswordHash(null); // Null password field

        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User updated = userService.updateUser(updatePayload);

        assertEquals("hashed_password_123", updated.getPasswordHash());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    @DisplayName("updateUser - Skips password encoding when payload hash matches existing hash")
    void updateUser_SamePasswordHash_SkipsEncoding() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(mockUser));

        User updatePayload = new User();
        updatePayload.setId(10L);
        updatePayload.setPasswordHash("hashed_password_123"); // Exact same hash

        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User updated = userService.updateUser(updatePayload);

        assertEquals("hashed_password_123", updated.getPasswordHash());
        verify(passwordEncoder, never()).encode(anyString());
    }
}