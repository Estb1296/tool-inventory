package com.restaurant.saas_backend.integration;

import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class AdminCategoryControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository; // 1. Inject UserRepository

    private Restaurant testRestaurant;
    private Category category1;

    @BeforeEach
    void setUp() {
        // Clear repositories to ensure a clean state per test
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // Seed test restaurant
        testRestaurant = new Restaurant();
        testRestaurant.setName("Admin Test Bistro");
        testRestaurant.setEmail("bistro@test.com");
        testRestaurant = restaurantRepository.save(testRestaurant);

        // Seed Admin User matching the subject in your test JWT (admin@system.com)
        User adminUser = new User();
        adminUser.setEmail("admin@system.com"); // Must match the email used in your JWT token generator
        adminUser.setFirstName("Admin");
        adminUser.setLastName("User");
        adminUser.setPasswordHash("hashedPassword123!");
        adminUser.setRole(Role.RESTAURANT_ADMIN);
        adminUser.setRestaurant(testRestaurant);
        adminUser.setActivated(true);
        userRepository.save(adminUser);

        // ===== Seed Super Admin User =====
        User superAdminUser = new User();
        superAdminUser.setEmail("superadmin@system.com");
        superAdminUser.setFirstName("SuperAdmin");
        superAdminUser.setLastName("User");
        superAdminUser.setPasswordHash("hashedPassword123!");
        superAdminUser.setRole(Role.ROLE_SUPER_ADMIN);
        superAdminUser.setRestaurant(testRestaurant); // or null if super admins aren't tied to a specific restaurant
        superAdminUser.setActivated(true);
        userRepository.save(superAdminUser);

        // Seed test categories associated with the restaurant
        category1 = new Category();
        category1.setName("Appetizers");
        category1.setDescription("Starter dishes");
        category1.setRestaurant(testRestaurant);
        category1 = categoryRepository.save(category1);

        Category category2 = new Category();
        category2.setName("Main Course");
        category2.setDescription("Entrees and mains");
        category2.setRestaurant(testRestaurant);
        categoryRepository.save(category2);
    }

    // =========================================================================
    // GET /api/v1/admin/categories/restaurant/{restaurantId}
    // =========================================================================

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    @DisplayName("GET /restaurant/{restaurantId} - Admin can retrieve all categories for a specific restaurant")
    void getCategoriesForRestaurant_AsAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("Appetizers", "Main Course")));
    }

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    @DisplayName("GET /restaurant/{restaurantId} - Super Admin can retrieve all categories for a specific restaurant")
    void getCategoriesForRestaurant_AsSuperAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @WithMockUser(username = "staff@bistro.com", roles = {"STAFF"})
    @DisplayName("GET /restaurant/{restaurantId} - Non-admin roles (STAFF) receive 403 Forbidden")
    void getCategoriesForRestaurant_AsStaff_Forbidden() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // GET /api/v1/admin/categories/restaurant/{restaurantId}/category/{categoryId}
    // =========================================================================

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    @DisplayName("GET /restaurant/{restaurantId}/category/{categoryId} - Admin can fetch specific category by IDs")
    void getCategoryByIdAndRestaurant_AsAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories/restaurant/{restaurantId}/category/{categoryId}",
                        testRestaurant.getId(), category1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(category1.getId().intValue())))
                .andExpect(jsonPath("$.name", is("Appetizers")))
                .andExpect(jsonPath("$.description", is("Starter dishes")));
    }

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    @DisplayName("GET /restaurant/{restaurantId}/category/{categoryId} - Non-existent IDs return error/not found")
    void getCategoryByIdAndRestaurant_NotFound() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories/restaurant/{restaurantId}/category/{categoryId}",
                        testRestaurant.getId(), 99999L)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .accept(org.springframework.http.MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode", is("NOT_FOUND")))
                .andExpect(jsonPath("$.message", containsString("Category not found with id: 99999")));
    }

    // =========================================================================
    // GET /api/v1/admin/categories/restaurant/{restaurantId}/check-name
    // =========================================================================

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    @DisplayName("GET /check-name - Returns true when category name exists in restaurant")
    void checkCategoryNameExists_ReturnsTrue() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories/restaurant/{restaurantId}/check-name", testRestaurant.getId())
                        .param("name", "Appetizers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists", is(true)));
    }

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    @DisplayName("GET /check-name - Returns false when category name does not exist in restaurant")
    void checkCategoryNameExists_ReturnsFalse() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories/restaurant/{restaurantId}/check-name", testRestaurant.getId())
                        .param("name", "Desserts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists", is(false)));
    }

    // =========================================================================
    // Security Unauthenticated Checks
    // =========================================================================

    @Test
    @DisplayName("GET /api/v1/admin/categories/** - Unauthenticated requests return 401 Unauthorized")
    void unauthenticated_Returns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isUnauthorized());
    }
}
