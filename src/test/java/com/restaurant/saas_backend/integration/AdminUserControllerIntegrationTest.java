package com.restaurant.saas_backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class AdminUserControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Restaurant testRestaurant;
    private User seededStaffUser;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // Seed Restaurant
        testRestaurant = new Restaurant();
        testRestaurant.setName("Bistro One");
        testRestaurant.setEmail("bistro1@test.com");
        testRestaurant = restaurantRepository.save(testRestaurant);

        // Seed Super Admin User (matching test JWT subject superadmin@system.com)
        User superAdminUser = new User();
        superAdminUser.setEmail("superadmin@system.com");
        superAdminUser.setFirstName("Super");
        superAdminUser.setLastName("Admin");
        superAdminUser.setPasswordHash("hashedPassword123!");
        superAdminUser.setRole(Role.ROLE_SUPER_ADMIN);
        superAdminUser.setRestaurant(testRestaurant);
        superAdminUser.setActivated(true);
        userRepository.save(superAdminUser);

        // Seed Regular Admin User
        User adminUser = new User();
        adminUser.setEmail("admin@system.com");
        adminUser.setFirstName("Admin");
        adminUser.setLastName("User");
        adminUser.setPasswordHash("hashedPassword123!");
        adminUser.setRole(Role.ROLE_RESTAURANT_ADMIN);
        adminUser.setRestaurant(testRestaurant);
        adminUser.setActivated(true);
        userRepository.save(adminUser);

        // Seed Existing Staff User
        seededStaffUser = new User();
        seededStaffUser.setEmail("staff.john@bistro.com");
        seededStaffUser.setFirstName("John");
        seededStaffUser.setLastName("Doe");
        seededStaffUser.setPasswordHash("hashedPassword123!");
        seededStaffUser.setRole(Role.ROLE_STAFF);
        seededStaffUser.setRestaurant(testRestaurant);
        seededStaffUser.setActivated(true);
        seededStaffUser = userRepository.save(seededStaffUser);
    }

    // ============================================
    // READ OPERATIONS
    // ============================================

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void getUsersByRestaurant_AsAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].email", containsInAnyOrder(
                        "superadmin@system.com",
                        "admin@system.com",
                        "staff.john@bistro.com"
                )));
    }

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void getUserById_AsAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users/{userId}", seededStaffUser.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(seededStaffUser.getId().intValue())))
                .andExpect(jsonPath("$.email", is("staff.john@bistro.com")))
                .andExpect(jsonPath("$.role", is("ROLE_STAFF")));
    }

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void getUserById_NotFound_Returns404() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users/{userId}", 99999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", notNullValue()));
    }

    // ============================================
    // WRITE OPERATIONS
    // ============================================

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void createStaffUser_AsAdmin_Success() throws Exception {
        User newStaff = new User();
        newStaff.setEmail("staff.jane@bistro.com");
        newStaff.setFirstName("Jane");
        newStaff.setLastName("Smith");
        newStaff.setPasswordHash("rawPassword123!");
        newStaff.setRestaurant(testRestaurant);
        newStaff.setActivated(true);

        mockMvc.perform(post("/api/v1/admin/users/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newStaff)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.email", is("staff.jane@bistro.com")))
                .andExpect(jsonPath("$.role", is("ROLE_STAFF")));
    }

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void createStaffUser_AsSuperAdmin_Success() throws Exception {
        User newStaff = new User();
        newStaff.setEmail("staff.super@bistro.com");
        newStaff.setFirstName("Super");
        newStaff.setLastName("Staff");
        newStaff.setPasswordHash("rawPassword123!");
        newStaff.setRestaurant(testRestaurant);
        newStaff.setActivated(true);

        mockMvc.perform(post("/api/v1/admin/users/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newStaff)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role", is("ROLE_STAFF")));
    }

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void deleteUser_AsAdmin_Success() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/users/{userId}", seededStaffUser.getId()))
                .andExpect(status().isNoContent());

        // Verify profile no longer exists
        mockMvc.perform(get("/api/v1/admin/users/{userId}", seededStaffUser.getId()))
                .andExpect(status().isNotFound());
    }

    // ============================================
    // SECURITY & AUTHORIZATION TESTS
    // ============================================

    @Test
    @WithMockUser(username = "staff.john@bistro.com", roles = {"STAFF"})
    void adminUserEndpoints_AsStaff_ReturnsForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminUserEndpoints_Unauthenticated_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isUnauthorized());
    }
}