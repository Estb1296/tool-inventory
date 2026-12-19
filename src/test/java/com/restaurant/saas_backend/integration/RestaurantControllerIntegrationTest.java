package com.restaurant.saas_backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.CustomUserDetailsService.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.securityContext;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class RestaurantControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Restaurant primaryRestaurant;
    private User staffUser;
    private User adminUser;
    private User superAdminUser;
    private User customerUser;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // 1. Setup Primary Restaurant with subscriptionStatus
        primaryRestaurant = new Restaurant();
        primaryRestaurant.setName("Gourmet Kitchen");
        primaryRestaurant.setEmail("contact@gourmetkitchen.com");
        primaryRestaurant.setPhone("1234567890");
        primaryRestaurant.setAddress("123 Main St");
        primaryRestaurant.setSubscriptionStatus("ACTIVE"); // Set subscription status required for filtering
        primaryRestaurant = restaurantRepository.save(primaryRestaurant);

        // 2. Setup Users
        staffUser = createUser("staff@restaurant.com", Role.ROLE_STAFF, primaryRestaurant);
        adminUser = createUser("admin@restaurant.com", Role.ROLE_RESTAURANT_ADMIN, primaryRestaurant);
        superAdminUser = createUser("superadmin@platform.com", Role.ROLE_SUPER_ADMIN, primaryRestaurant);
        customerUser = createUser("customer@domain.com", Role.ROLE_CUSTOMER, primaryRestaurant);

        // 3. Link ownerId on primary restaurant
        primaryRestaurant.setOwnerId(adminUser.getId());
        primaryRestaurant = restaurantRepository.save(primaryRestaurant);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private User createUser(String email, Role role, Restaurant restaurant) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("hashed_password_123");
        user.setFirstName("Test");
        user.setLastName("User");
        user.setActivated(true);
        user.setRole(role);
        user.setRestaurant(restaurant);
        return userRepository.save(user);
    }

    protected RequestPostProcessor authenticatedUser(User user) {
        return request -> {
            CustomUserDetails principal = new CustomUserDetails(
                    user.getId(),
                    user.getEmail(),
                    user.getPasswordHash(),
                    user.getRestaurant() != null ? user.getRestaurant().getId() : null,
                    List.of(new SimpleGrantedAuthority(user.getRole().name()))
            );

            org.springframework.security.authentication.UsernamePasswordAuthenticationToken auth =
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            principal, null, principal.getAuthorities()
                    );

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);

            return securityContext(context).postProcessRequest(request);
        };
    }

    // =========================================================================
    // 1. PUBLIC / ONBOARDING ENDPOINTS
    // =========================================================================
    @Nested
    @DisplayName("Public Onboarding Endpoints")
    class PublicEndpointsTests {

        @Test
        @DisplayName("POST /api/v1/restaurants/onboard -> Should create restaurant successfully")
        void onboardRestaurant_Success() throws Exception {
            Restaurant newRestaurant = new Restaurant();
            newRestaurant.setName("Bistro Central");
            newRestaurant.setEmail("info@bistrocentral.com");
            newRestaurant.setPhone("9876543210");
            newRestaurant.setAddress("456 Market St");

            mockMvc.perform(post("/api/v1/restaurants/onboard")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(newRestaurant)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.name", is("Bistro Central")))
                    .andExpect(jsonPath("$.email", is("info@bistrocentral.com")));
        }

        @Test
        @DisplayName("GET /api/v1/restaurants/check-email -> Should return availability status")
        void checkEmailAvailability_ReturnsAvailability() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants/check-email")
                            .param("email", "available@test.com"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.available").exists());
        }
    }

    // =========================================================================
    // 2. IMPLICIT TENANT ENDPOINTS (STORE STAFF / ADMIN)
    // =========================================================================
    @Nested
    @DisplayName("GET & PUT /api/v1/restaurants/me")
    class ImplicitTenantEndpointsTests {

        @Test
        @DisplayName("GET /me - When unauthenticated -> Returns 401")
        void getCurrentProfile_Unauthenticated_Returns401() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants/me"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("GET /me - When role is CUSTOMER -> Returns 403")
        void getCurrentProfile_CustomerRole_Returns403() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants/me")
                            .with(authenticatedUser(customerUser)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /me - When role is STAFF -> Returns 200 OK")
        void getCurrentProfile_StaffUser_ReturnsProfile() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants/me")
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name", is("Gourmet Kitchen")))
                    .andExpect(jsonPath("$.email", is("contact@gourmetkitchen.com")));
        }

        @Test
        @DisplayName("PUT /me - When role is STAFF -> Returns 403 Forbidden")
        void updateCurrentProfile_StaffUser_Returns403() throws Exception {
            Restaurant updates = new Restaurant();
            updates.setName("New Name");

            mockMvc.perform(put("/api/v1/restaurants/me")
                            .with(authenticatedUser(staffUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updates)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("PUT /me - When role is ADMIN -> Updates store details with 200 OK")
        void updateCurrentProfile_AdminUser_ReturnsUpdatedProfile() throws Exception {
            Restaurant updates = new Restaurant();
            updates.setName("Gourmet Kitchen Updated");
            updates.setPhone("5554443333");

            mockMvc.perform(put("/api/v1/restaurants/me")
                            .with(authenticatedUser(adminUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updates)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name", is("Gourmet Kitchen Updated")))
                    .andExpect(jsonPath("$.phone", is("5554443333")));
        }
    }

    // =========================================================================
    // 3. EXPLICIT / PLATFORM ADMIN ENDPOINTS
    // =========================================================================
    @Nested
    @DisplayName("Explicit / Platform Admin Endpoints")
    class ExplicitPlatformAdminEndpointsTests {

        @Test
        @DisplayName("GET /api/v1/restaurants - Non SUPER_ADMIN returns 403")
        void getAllRestaurants_AdminRole_Returns403() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants")
                            .with(authenticatedUser(adminUser)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/v1/restaurants - SUPER_ADMIN returns all restaurants")
        void getAllRestaurants_SuperAdmin_ReturnsList() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants")
                            .with(authenticatedUser(superAdminUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].name", is("Gourmet Kitchen")));
        }

        @Test
        @DisplayName("GET /api/v1/restaurants/{id} - STAFF returns restaurant by ID")
        void getRestaurantById_StaffRole_ReturnsRestaurant() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants/" + primaryRestaurant.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(primaryRestaurant.getId().intValue())));
        }

        @Test
        @DisplayName("GET /api/v1/restaurants/by-email - ADMIN returns restaurant by email")
        void getRestaurantByEmail_AdminRole_ReturnsRestaurant() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants/by-email")
                            .param("email", "contact@gourmetkitchen.com")
                            .with(authenticatedUser(adminUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email", is("contact@gourmetkitchen.com")));
        }

        @Test
        @DisplayName("GET /api/v1/restaurants/owner/{ownerId} - ADMIN returns owner restaurants")
        void getRestaurantsByOwner_AdminRole_ReturnsList() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants/owner/" + adminUser.getId())
                            .with(authenticatedUser(adminUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].ownerId", is(adminUser.getId().intValue())));
        }

        @Test
        @DisplayName("GET /api/v1/restaurants/status/{status} - Non SUPER_ADMIN returns 403")
        void getRestaurantsByStatus_AdminRole_Returns403() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants/status/ACTIVE")
                            .with(authenticatedUser(adminUser)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/v1/restaurants/status/{status} - SUPER_ADMIN returns list")
        void getRestaurantsByStatus_SuperAdmin_ReturnsList() throws Exception {
            mockMvc.perform(get("/api/v1/restaurants/status/ACTIVE")
                            .with(authenticatedUser(superAdminUser)))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("PATCH /api/v1/restaurants/{id}/subscription - SUPER_ADMIN updates subscription")
        void updateSubscriptionStatus_SuperAdmin_ReturnsUpdatedRestaurant() throws Exception {
            mockMvc.perform(patch("/api/v1/restaurants/" + primaryRestaurant.getId() + "/subscription")
                            .param("status", "ACTIVE")
                            .with(authenticatedUser(superAdminUser)))
                    .andExpect(status().isOk());
        }
    }
}
