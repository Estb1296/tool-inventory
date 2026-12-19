package com.restaurant.saas_backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.MenuItem;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.MenuItemRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class AdminMenuItemControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Restaurant testRestaurant;
    private Category testCategory;
    private MenuItem availableItem;
    private MenuItem unavailableItem;

    @BeforeEach
    void setUp() {
        menuItemRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // Seed Restaurant
        testRestaurant = new Restaurant();
        testRestaurant.setName("Demo Bistro");
        testRestaurant.setEmail("demo@bistro.com");
        testRestaurant = restaurantRepository.save(testRestaurant);

        // Seed Admin User
        User adminUser = new User();
        adminUser.setEmail("admin@system.com");
        adminUser.setFirstName("Admin");
        adminUser.setLastName("User");
        adminUser.setPasswordHash("hashedPassword123!");
        adminUser.setRole(Role.RESTAURANT_ADMIN);
        adminUser.setRestaurant(testRestaurant);
        adminUser.setActivated(true);
        userRepository.save(adminUser);

        // Seed Super Admin User
        User superAdminUser = new User();
        superAdminUser.setEmail("superadmin@system.com");
        superAdminUser.setFirstName("Super");
        superAdminUser.setLastName("Admin");
        superAdminUser.setPasswordHash("hashedPassword123!");
        superAdminUser.setRole(Role.ROLE_SUPER_ADMIN);
        superAdminUser.setRestaurant(testRestaurant);
        superAdminUser.setActivated(true);
        userRepository.save(superAdminUser);

        // Seed Category
        testCategory = new Category();
        testCategory.setName("Entrees");
        testCategory.setDescription("Main course items");
        testCategory.setRestaurant(testRestaurant);
        testCategory = categoryRepository.save(testCategory);

        // Seed Available MenuItem
        availableItem = new MenuItem();
        availableItem.setName("Truffle Burger");
        availableItem.setDescription("Brioche bun, wagyu beef");
        availableItem.setPrice(new BigDecimal("18.99"));
        availableItem.setAvailable(true);
        availableItem.setRestaurant(testRestaurant);
        availableItem.setCategory(testCategory);
        availableItem = menuItemRepository.save(availableItem);

        // Seed Unavailable MenuItem
        unavailableItem = new MenuItem();
        unavailableItem.setName("Seasonal Soup");
        unavailableItem.setDescription("Chef's special");
        unavailableItem.setPrice(new BigDecimal("8.50"));
        unavailableItem.setAvailable(false);
        unavailableItem.setRestaurant(testRestaurant);
        unavailableItem.setCategory(testCategory);
        unavailableItem = menuItemRepository.save(unavailableItem);
    }

    // ============================================
    // READ TESTS
    // ============================================

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void getMenuItemsForRestaurant_AsAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/menu-items/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("Truffle Burger", "Seasonal Soup")));
    }

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void getMenuItemsForRestaurant_AsSuperAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/menu-items/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void getMenuItemsByRestaurantAndCategory_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/menu-items/restaurant/{restaurantId}/category/{categoryId}",
                        testRestaurant.getId(), testCategory.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].category.name", is("Entrees")));
    }

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void getAvailableMenuItemsForRestaurant_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/menu-items/restaurant/{restaurantId}/available", testRestaurant.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Truffle Burger")));
    }

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void getAvailableMenuItemsByRestaurantAndCategory_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/menu-items/restaurant/{restaurantId}/available/category/{categoryId}",
                        testRestaurant.getId(), testCategory.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].available", is(true)));
    }

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void getMenuItemById_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/menu-items/{menuItemId}", availableItem.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Truffle Burger")))
                .andExpect(jsonPath("$.price", is(18.99)));
    }

    // ============================================
    // CUD WRITE TESTS
    // ============================================

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void createMenuItemForRestaurant_AsSuperAdmin_Success() throws Exception {
        MenuItem newItem = new MenuItem();
        newItem.setName("Lobster Roll");
        newItem.setDescription("Fresh lobster with butter");
        newItem.setPrice(new BigDecimal("24.99"));
        newItem.setAvailable(true);

        mockMvc.perform(post("/api/v1/admin/menu-items/restaurant/{restaurantId}/category/{categoryId}",
                        testRestaurant.getId(), testCategory.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newItem)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name", is("Lobster Roll")))
                .andExpect(jsonPath("$.price", is(24.99)));
    }

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void updateMenuItemForRestaurant_AsAdmin_Success() throws Exception {
        MenuItem updatePayload = new MenuItem();
        updatePayload.setName("Updated Truffle Burger");
        updatePayload.setDescription("Updated description");
        updatePayload.setPrice(new BigDecimal("21.99"));
        updatePayload.setAvailable(true);

        mockMvc.perform(put("/api/v1/admin/menu-items/{menuItemId}/restaurant/{restaurantId}",
                        availableItem.getId(), testRestaurant.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Updated Truffle Burger")))
                .andExpect(jsonPath("$.price", is(21.99)));
    }

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void deleteMenuItemForRestaurant_AsSuperAdmin_Success() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/menu-items/{menuItemId}/restaurant/{restaurantId}",
                        unavailableItem.getId(), testRestaurant.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/admin/menu-items/{menuItemId}", unavailableItem.getId()))
                .andExpect(status().isNotFound());
    }

    // ============================================
    // SECURITY REJECTION TESTS
    // ============================================

    @Test
    @WithMockUser(username = "staff@system.com", roles = {"STAFF"})
    void adminEndpoints_AsStaff_ReturnsForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/admin/menu-items/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminEndpoints_Unauthenticated_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/admin/menu-items/restaurant/{restaurantId}", testRestaurant.getId()))
                .andExpect(status().isUnauthorized());
    }
}