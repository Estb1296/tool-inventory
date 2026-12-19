package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.SecurityUtils;
import com.restaurant.saas_backend.service.RestaurantService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RestaurantServiceTest {

    @Mock
    private RestaurantRepository restaurantRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RestaurantService restaurantService;

    private MockedStatic<SecurityUtils> mockedSecurityUtils;

    private User mockStaffUser;
    private User mockAdminUser;
    private Restaurant mockRestaurant;

    @BeforeEach
    void setUp() {
        mockedSecurityUtils = mockStatic(SecurityUtils.class);

        mockRestaurant = new Restaurant();
        mockRestaurant.setId(1L);
        mockRestaurant.setName("Bistro Central");
        mockRestaurant.setEmail("contact@bistro.com");
        mockRestaurant.setSubscriptionStatus("ACTIVE");

        mockStaffUser = new User();
        mockStaffUser.setId(10L);
        mockStaffUser.setEmail("staff@bistro.com");
        mockStaffUser.setRole(Role.ROLE_STAFF);
        mockStaffUser.setRestaurant(mockRestaurant);

        mockAdminUser = new User();
        mockAdminUser.setId(99L);
        mockAdminUser.setEmail("admin@platform.com");
        mockAdminUser.setRole(Role.SUPER_ADMIN);
        mockAdminUser.setRestaurant(null);
    }

    @AfterEach
    void tearDown() {
        mockedSecurityUtils.close();
    }

    private void mockAuthenticatedUser(User user) {
        mockedSecurityUtils.when(SecurityUtils::getCurrentUsername).thenReturn(Optional.of(user.getEmail()));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }

    // ==========================================
    // 1. PUBLIC / ONBOARDING FLOW TESTS
    // ==========================================

    @Nested
    @DisplayName("Public & Onboarding Flows")
    class OnboardingFlowTests {

        @Test
        @DisplayName("createRestaurant - Success with default TRIAL status")
        void createRestaurant_Success_DefaultTrial() {
            Restaurant newRestaurant = new Restaurant();
            newRestaurant.setName("  New Cafe ");
            newRestaurant.setEmail("  INFO@NEWCAFE.COM ");

            when(restaurantRepository.existsByEmail("info@newcafe.com")).thenReturn(false);
            when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(inv -> inv.getArgument(0));

            Restaurant created = restaurantService.createRestaurant(newRestaurant);

            assertNotNull(created);
            assertEquals("info@newcafe.com", created.getEmail());
            assertEquals("TRIAL", created.getSubscriptionStatus());
            verify(restaurantRepository).save(newRestaurant);
        }

        @Test
        @DisplayName("createRestaurant - Success preserving customized subscription status")
        void createRestaurant_Success_CustomStatus() {
            Restaurant newRestaurant = new Restaurant();
            newRestaurant.setName("New Cafe");
            newRestaurant.setEmail("info@newcafe.com");
            newRestaurant.setSubscriptionStatus(" active ");

            when(restaurantRepository.existsByEmail("info@newcafe.com")).thenReturn(false);
            when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(inv -> inv.getArgument(0));

            Restaurant created = restaurantService.createRestaurant(newRestaurant);

            assertEquals("ACTIVE", created.getSubscriptionStatus());
        }

        @Test
        @DisplayName("createRestaurant - Throws InvalidInputException when object is null")
        void createRestaurant_NullRestaurant_ThrowsException() {
            assertThrows(InvalidInputException.class, () -> restaurantService.createRestaurant(null));
        }

        @Test
        @DisplayName("createRestaurant - Throws InvalidInputException when name is empty")
        void createRestaurant_EmptyName_ThrowsException() {
            Restaurant newRestaurant = new Restaurant();
            newRestaurant.setName("   ");
            newRestaurant.setEmail("test@cafe.com");

            assertThrows(InvalidInputException.class, () -> restaurantService.createRestaurant(newRestaurant));
        }

        @Test
        @DisplayName("createRestaurant - Throws InvalidInputException when email is empty")
        void createRestaurant_EmptyEmail_ThrowsException() {
            Restaurant newRestaurant = new Restaurant();
            newRestaurant.setName("Cafe Name");
            newRestaurant.setEmail("   ");

            assertThrows(InvalidInputException.class, () -> restaurantService.createRestaurant(newRestaurant));
        }

        @Test
        @DisplayName("createRestaurant - Throws InvalidInputException when email already exists")
        void createRestaurant_DuplicateEmail_ThrowsException() {
            Restaurant newRestaurant = new Restaurant();
            newRestaurant.setName("New Cafe");
            newRestaurant.setEmail("contact@bistro.com");

            when(restaurantRepository.existsByEmail("contact@bistro.com")).thenReturn(true);

            assertThrows(InvalidInputException.class, () -> restaurantService.createRestaurant(newRestaurant));
            verify(restaurantRepository, never()).save(any());
        }

        @Test
        @DisplayName("checkEmailAvailability - Returns true when available")
        void checkEmailAvailability_Available_ReturnsTrue() {
            when(restaurantRepository.existsByEmail("available@test.com")).thenReturn(false);

            boolean isAvailable = restaurantService.checkEmailAvailability(" AVAILABLE@TEST.COM ");

            assertTrue(isAvailable);
            verify(restaurantRepository).existsByEmail("available@test.com");
        }

        @Test
        @DisplayName("checkEmailAvailability - Throws InvalidInputException on null or empty input")
        void checkEmailAvailability_Empty_ThrowsException() {
            assertThrows(InvalidInputException.class, () -> restaurantService.checkEmailAvailability(null));
            assertThrows(InvalidInputException.class, () -> restaurantService.checkEmailAvailability("  "));
        }
    }

    // ==========================================
    // 2. STORE STAFF / IMPLICIT TENANT TESTS
    // ==========================================

    @Nested
    @DisplayName("Store Staff Tenant Flows")
    class StoreStaffFlowTests {

        @Test
        @DisplayName("getCurrentRestaurantProfile - Success")
        void getCurrentRestaurantProfile_Success() {
            mockAuthenticatedUser(mockStaffUser);
            when(restaurantRepository.findById(1L)).thenReturn(Optional.of(mockRestaurant));

            Restaurant profile = restaurantService.getCurrentRestaurantProfile();

            assertNotNull(profile);
            assertEquals(1L, profile.getId());
            assertEquals("Bistro Central", profile.getName());
        }

        @Test
        @DisplayName("getCurrentRestaurantProfile - Throws ResourceNotFoundException when restaurant missing")
        void getCurrentRestaurantProfile_NotFound_ThrowsException() {
            mockAuthenticatedUser(mockStaffUser);
            when(restaurantRepository.findById(1L)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () -> restaurantService.getCurrentRestaurantProfile());
        }

        @Test
        @DisplayName("updateCurrentRestaurantProfile - Updates trimmed fields and saves")
        void updateCurrentRestaurantProfile_Success() {
            mockAuthenticatedUser(mockStaffUser);
            when(restaurantRepository.findById(1L)).thenReturn(Optional.of(mockRestaurant));
            when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(inv -> inv.getArgument(0));

            Restaurant updateDetails = new Restaurant();
            updateDetails.setName(" Updated Bistro ");
            updateDetails.setPhone(" 555-0199 ");
            updateDetails.setAddress(" 123 Main St ");

            Restaurant updated = restaurantService.updateCurrentRestaurantProfile(updateDetails);

            assertEquals("Updated Bistro", updated.getName());
            assertEquals("555-0199", updated.getPhone());
            assertEquals("123 Main St", updated.getAddress());
            verify(restaurantRepository).save(mockRestaurant);
        }

        @Test
        @DisplayName("getCurrentUserRestaurantId - Throws IllegalStateException if unassigned user")
        void getCurrentUserRestaurantId_UnassignedUser_ThrowsException() {
            User unassignedUser = new User();
            unassignedUser.setEmail("unassigned@test.com");
            unassignedUser.setRestaurant(null);

            mockAuthenticatedUser(unassignedUser);

            assertThrows(IllegalStateException.class, () -> restaurantService.getCurrentUserRestaurantId());
        }
    }

    // ==========================================
    // 3. ADMIN & EXPLICIT TENANT TESTS
    // ==========================================

    @Nested
    @DisplayName("Admin & Multi-Tenant Access Control")
    class AdminAndTenantAccessTests {

        @Test
        @DisplayName("getAllRestaurants - Returns all records")
        void getAllRestaurants_Success() {
            when(restaurantRepository.findAll()).thenReturn(List.of(mockRestaurant));

            List<Restaurant> result = restaurantService.getAllRestaurants();

            assertEquals(1, result.size());
            verify(restaurantRepository).findAll();
        }

        @Test
        @DisplayName("getRestaurantById - Super Admin can access any restaurant")
        void getRestaurantById_SuperAdmin_Success() {
            mockAuthenticatedUser(mockAdminUser);
            when(restaurantRepository.findById(1L)).thenReturn(Optional.of(mockRestaurant));

            Restaurant result = restaurantService.getRestaurantById(1L);

            assertNotNull(result);
            assertEquals(1L, result.getId());
        }

        @Test
        @DisplayName("getRestaurantById - Staff accessing own tenant succeeds")
        void getRestaurantById_OwnTenant_Success() {
            mockAuthenticatedUser(mockStaffUser); // Tenant ID is 1L
            when(restaurantRepository.findById(1L)).thenReturn(Optional.of(mockRestaurant));

            Restaurant result = restaurantService.getRestaurantById(1L);

            assertNotNull(result);
            assertEquals(1L, result.getId());
        }

        @Test
        @DisplayName("getRestaurantById - Staff accessing another tenant throws AccessDeniedException")
        void getRestaurantById_CrossTenant_ThrowsException() {
            mockAuthenticatedUser(mockStaffUser); // Tenant ID is 1L

            assertThrows(AccessDeniedException.class, () -> restaurantService.getRestaurantById(2L));
        }

        @Test
        @DisplayName("getRestaurantById - Invalid ID throws InvalidInputException")
        void getRestaurantById_InvalidId_ThrowsException() {
            assertThrows(InvalidInputException.class, () -> restaurantService.getRestaurantById(0L));
            assertThrows(InvalidInputException.class, () -> restaurantService.getRestaurantById(null));
        }

        @Test
        @DisplayName("getRestaurantByEmail - Super Admin retrieves successfully")
        void getRestaurantByEmail_Admin_Success() {
            mockAuthenticatedUser(mockAdminUser);
            when(restaurantRepository.findByEmail("contact@bistro.com")).thenReturn(Optional.of(mockRestaurant));

            Restaurant result = restaurantService.getRestaurantByEmail(" CONTACT@BISTRO.COM ");

            assertNotNull(result);
            assertEquals("contact@bistro.com", result.getEmail());
        }

        @Test
        @DisplayName("getRestaurantByEmail - Throws InvalidInputException on null/empty input")
        void getRestaurantByEmail_EmptyInput_ThrowsException() {
            assertThrows(InvalidInputException.class, () -> restaurantService.getRestaurantByEmail("   "));
        }

        @Test
        @DisplayName("getRestaurantsByOwner - Non-admin accessing another user's records throws AccessDeniedException")
        void getRestaurantsByOwner_UnauthorizedUser_ThrowsException() {
            mockAuthenticatedUser(mockStaffUser); // ID is 10L

            assertThrows(AccessDeniedException.class, () -> restaurantService.getRestaurantsByOwner(20L));
        }

        @Test
        @DisplayName("getRestaurantsByOwner - Super Admin retrieves owner restaurants")
        void getRestaurantsByOwner_Admin_Success() {
            mockAuthenticatedUser(mockAdminUser);
            when(restaurantRepository.findByOwnerId(20L)).thenReturn(List.of(mockRestaurant));

            List<Restaurant> results = restaurantService.getRestaurantsByOwner(20L);

            assertFalse(results.isEmpty());
            assertEquals(1, results.size());
        }

        @Test
        @DisplayName("getRestaurantsByOwner - Throws ResourceNotFoundException when list is empty")
        void getRestaurantsByOwner_Empty_ThrowsException() {
            mockAuthenticatedUser(mockAdminUser);
            when(restaurantRepository.findByOwnerId(20L)).thenReturn(Collections.emptyList());

            assertThrows(ResourceNotFoundException.class, () -> restaurantService.getRestaurantsByOwner(20L));
        }

        @Test
        @DisplayName("getRestaurantsBySubscriptionStatus - Non-admin throws AccessDeniedException")
        void getRestaurantsBySubscriptionStatus_NonAdmin_ThrowsException() {
            mockAuthenticatedUser(mockStaffUser);

            assertThrows(AccessDeniedException.class,
                    () -> restaurantService.getRestaurantsBySubscriptionStatus("ACTIVE"));
        }

        @Test
        @DisplayName("getRestaurantsBySubscriptionStatus - Empty status throws InvalidInputException")
        void getRestaurantsBySubscriptionStatus_EmptyStatus_ThrowsException() {
            assertThrows(InvalidInputException.class,
                    () -> restaurantService.getRestaurantsBySubscriptionStatus("   "));
        }

        @Test
        @DisplayName("getRestaurantsBySubscriptionStatus - Admin returns matching restaurants")
        void getRestaurantsBySubscriptionStatus_Admin_Success() {
            mockAuthenticatedUser(mockAdminUser);
            when(restaurantRepository.findBySubscriptionStatus("ACTIVE")).thenReturn(List.of(mockRestaurant));

            List<Restaurant> result = restaurantService.getRestaurantsBySubscriptionStatus("active");

            assertEquals(1, result.size());
            verify(restaurantRepository).findBySubscriptionStatus("ACTIVE");
        }

        @Test
        @DisplayName("getRestaurantsBySubscriptionStatus - Admin receiving empty list throws ResourceNotFoundException")
        void getRestaurantsBySubscriptionStatus_NotFound_ThrowsException() {
            mockAuthenticatedUser(mockAdminUser);
            when(restaurantRepository.findBySubscriptionStatus("ACTIVE")).thenReturn(Collections.emptyList());

            assertThrows(ResourceNotFoundException.class,
                    () -> restaurantService.getRestaurantsBySubscriptionStatus("ACTIVE"));
        }

        @Test
        @DisplayName("updateSubscriptionStatus - Success")
        void updateSubscriptionStatus_Success() {
            when(restaurantRepository.findById(1L)).thenReturn(Optional.of(mockRestaurant));
            when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(inv -> inv.getArgument(0));

            Restaurant updated = restaurantService.updateSubscriptionStatus(1L, "cancelled");

            assertEquals("CANCELLED", updated.getSubscriptionStatus());
            verify(restaurantRepository).save(mockRestaurant);
        }

        @Test
        @DisplayName("updateSubscriptionStatus - Invalid inputs throw InvalidInputException")
        void updateSubscriptionStatus_InvalidInput_ThrowsException() {
            assertThrows(InvalidInputException.class, () -> restaurantService.updateSubscriptionStatus(-1L, "ACTIVE"));
            assertThrows(InvalidInputException.class, () -> restaurantService.updateSubscriptionStatus(1L, "  "));
        }

        @Test
        @DisplayName("updateSubscriptionStatus - Throws ResourceNotFoundException when restaurant missing")
        void updateSubscriptionStatus_NotFound_ThrowsException() {
            when(restaurantRepository.findById(99L)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> restaurantService.updateSubscriptionStatus(99L, "ACTIVE"));
        }
    }
    // ==========================================
    // 4. MISSING HELPER & SECURITY EDGE CASES
    // ==========================================

    @Nested
    @DisplayName("Authentication & Helper Edge Cases")
    class AuthenticationAndHelperEdgeCases {

        @Test
        @DisplayName("getCurrentAuthenticatedUser - Throws IllegalStateException when SecurityContext has no username")
        void getCurrentAuthenticatedUser_NoUsernameInContext_ThrowsException() {
            mockedSecurityUtils.when(SecurityUtils::getCurrentUsername).thenReturn(Optional.empty());

            assertThrows(IllegalStateException.class, () -> restaurantService.getCurrentUserRestaurantId());
        }

        @Test
        @DisplayName("getCurrentAuthenticatedUser - Throws ResourceNotFoundException when user missing from database")
        void getCurrentAuthenticatedUser_UserNotFoundInDb_ThrowsException() {
            mockedSecurityUtils.when(SecurityUtils::getCurrentUsername).thenReturn(Optional.of("missing@test.com"));
            when(userRepository.findByEmail("missing@test.com")).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () -> restaurantService.getCurrentUserRestaurantId());
        }

        @Test
        @DisplayName("isSuperAdmin - Returns false when user role is null or non-admin role")
        void isSuperAdmin_RoleNullOrNonAdmin_ReturnsFalse() {
            User nullRoleUser = new User();
            nullRoleUser.setId(5L);
            nullRoleUser.setEmail("norole@test.com");
            nullRoleUser.setRole(null);
            nullRoleUser.setRestaurant(mockRestaurant);

            mockAuthenticatedUser(nullRoleUser);

            assertThrows(AccessDeniedException.class, () -> restaurantService.getRestaurantById(99L));
        }

        @Test
        @DisplayName("getRestaurantsByOwner - Non-admin accessing own records succeeds")
        void getRestaurantsByOwner_NonAdminAccessingOwnRecords_Success() {
            mockAuthenticatedUser(mockStaffUser); // mockStaffUser ID is 10L
            when(restaurantRepository.findByOwnerId(10L)).thenReturn(List.of(mockRestaurant));

            List<Restaurant> results = restaurantService.getRestaurantsByOwner(10L);

            assertFalse(results.isEmpty());
            assertEquals(1, results.size());
            verify(restaurantRepository).findByOwnerId(10L);
        }
    }

    // ==========================================
    // 5. UPDATE PROFILE EDGE CASES
    // ==========================================

    @Nested
    @DisplayName("Update Profile Field Checks")
    class UpdateProfileEdgeCases {

        @Test
        @DisplayName("updateCurrentRestaurantProfile - Ignores empty name and null phone/address fields")
        void updateCurrentRestaurantProfile_EmptyNameAndNullFields_Ignored() {
            mockAuthenticatedUser(mockStaffUser);
            when(restaurantRepository.findById(1L)).thenReturn(Optional.of(mockRestaurant));
            when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(inv -> inv.getArgument(0));

            Restaurant updateDetails = new Restaurant();
            updateDetails.setName("   "); // Blank name ignored
            updateDetails.setPhone(null); // Null phone ignored
            updateDetails.setAddress(null); // Null address ignored

            Restaurant updated = restaurantService.updateCurrentRestaurantProfile(updateDetails);

            assertEquals("Bistro Central", updated.getName());
            verify(restaurantRepository).save(mockRestaurant);
        }

        @Test
        @DisplayName("getRestaurantByEmail - Throws ResourceNotFoundException when email not in DB")
        void getRestaurantByEmail_NotFound_ThrowsException() {
            when(restaurantRepository.findByEmail("nonexistent@test.com")).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> restaurantService.getRestaurantByEmail("nonexistent@test.com"));
        }
    }
}