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

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertFalse;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.securityContext;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class StaffMenuItemControllerIntegrationTest extends BaseIntegrationTest {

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

    private User staffUser;
    private User customerUser;

    private Category primaryCategory;

    private MenuItem activePrimaryItem;
    private MenuItem secondaryTenantItem;

    @BeforeEach
    void setUp() {
        menuItemRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // 1. Setup Primary Tenant
        Restaurant primaryRestaurant = new Restaurant();
        primaryRestaurant.setName("Gourmet Kitchen");
        primaryRestaurant.setEmail("contact@gourmetkitchen.com");
        primaryRestaurant.setPhone("1234567890");
        primaryRestaurant.setAddress("123 Main St");
        primaryRestaurant.setSubscriptionStatus("ACTIVE");
        primaryRestaurant = restaurantRepository.save(primaryRestaurant);

        // 2. Setup Secondary Tenant for Isolation Testing
        Restaurant secondaryRestaurant = new Restaurant();
        secondaryRestaurant.setName("Bistro Central");
        secondaryRestaurant.setEmail("info@bistrocentral.com");
        secondaryRestaurant.setPhone("9876543210");
        secondaryRestaurant.setAddress("456 Market St");
        secondaryRestaurant.setSubscriptionStatus("ACTIVE");
        secondaryRestaurant = restaurantRepository.save(secondaryRestaurant);

        // 3. Setup Authenticated Context Users
        User adminUser = createUser("admin@gourmetkitchen.com", Role.ROLE_RESTAURANT_ADMIN, primaryRestaurant);
        staffUser = createUser("staff@gourmetkitchen.com", Role.ROLE_STAFF, primaryRestaurant);
        customerUser = createUser("customer@domain.com", Role.ROLE_CUSTOMER, primaryRestaurant);

        primaryRestaurant.setOwnerId(adminUser.getId());
        primaryRestaurant = restaurantRepository.save(primaryRestaurant);

        // 4. Setup Categories
        primaryCategory = createCategory("Mains", primaryRestaurant);
        Category secondaryCategory = createCategory("Drinks", secondaryRestaurant);

        // 5. Setup Menu Items
        activePrimaryItem = createMenuItem("Cheeseburger", "Juicy beef burger", new BigDecimal("12.99"), true, primaryCategory, primaryRestaurant);
        createMenuItem("Seasonal Soup", "Winter special", new BigDecimal("6.50"), false, primaryCategory, primaryRestaurant);
        secondaryTenantItem = createMenuItem("Espresso", "Strong coffee", new BigDecimal("3.50"), true, secondaryCategory, secondaryRestaurant);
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

    private Category createCategory(String name, Restaurant restaurant) {
        Category category = new Category();
        category.setName(name);
        category.setDisplayOrder(1);
        category.setRestaurant(restaurant);
        return categoryRepository.save(category);
    }

    private MenuItem createMenuItem(String name, String description, BigDecimal price, boolean isAvailable, Category category, Restaurant restaurant) {
        MenuItem item = new MenuItem();
        item.setName(name);
        item.setDescription(description);
        item.setPrice(price);
        item.setAvailable(isAvailable);
        item.setCategory(category);
        item.setRestaurant(restaurant);
        return menuItemRepository.save(item);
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

    // ==========================================
    // 1. FULL INVENTORY (GET /api/v1/staff/menu-items)
    // ==========================================

    @Nested
    @DisplayName("GET /api/v1/staff/menu-items - Full Inventory Fetch")
    class GetFullInventoryTests {

        @Test
        @DisplayName("When unauthenticated -> Returns 401 Unauthorized")
        void getMenuItems_Unauthenticated_Returns401() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("When role is CUSTOMER -> Returns 403 Forbidden")
        void getMenuItems_CustomerRole_Returns403() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items")
                            .with(authenticatedUser(customerUser)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("When authenticated as STAFF -> Returns all tenant items (active and inactive)")
        void getMenuItems_StaffRole_Success() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items")
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        @DisplayName("GET /category/{categoryId} -> Returns items matching category within tenant")
        void getMenuItemsByCategory_StaffRole_Success() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items/category/" + primaryCategory.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].name", is("Cheeseburger")));
        }
    }

    // ==========================================
    // 2. POS REGISTER / AVAILABLE ITEMS
    // ==========================================

    @Nested
    @DisplayName("GET /api/v1/staff/menu-items/available - Active Inventory Fetch")
    class GetAvailableItemsTests {

        @Test
        @DisplayName("When authenticated as STAFF -> Returns active items only")
        void getAvailableMenuItems_StaffRole_ReturnsActiveOnly() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items/available")
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].name", is("Cheeseburger")))
                    .andExpect(jsonPath("$[0].available", is(true)));
        }

        @Test
        @DisplayName("GET /available/category/{categoryId} -> Returns active category items")
        void getAvailableMenuItemsByCategory_StaffRole_Success() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items/available/category/" + primaryCategory.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].name", is("Cheeseburger")));
        }
    }

    // ==========================================
    // 3. SINGLE ITEM LOOKUP (GET /api/v1/staff/menu-items/{id})
    // ==========================================

    @Nested
    @DisplayName("GET /api/v1/staff/menu-items/{id} - Single Item Fetch")
    class GetSingleMenuItemTests {

        @Test
        @DisplayName("When fetching own tenant item -> Returns 200 OK")
        void getMenuItemById_OwnTenant_Success() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items/" + activePrimaryItem.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(activePrimaryItem.getId().intValue())))
                    .andExpect(jsonPath("$.name", is("Cheeseburger")));
        }

        @Test
        @DisplayName("When fetching another tenant item -> Returns 404 Not Found")
        void getMenuItemById_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items/" + secondaryTenantItem.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isNotFound());
        }
    }

    // ==========================================
    // 4. WRITE OPERATIONS (POST, PUT, DELETE)
    // ==========================================

    @Nested
    @DisplayName("C.R.U.D. Operations - Create, Update, Delete Menu Items")
    class WriteOperationsTests {

        @Test
        @DisplayName("POST / -> Creates menu item bound implicitly to active tenant")
        void createMenuItem_StaffRole_Success() throws Exception {
            MenuItem newItem = new MenuItem();
            newItem.setName("French Fries");
            newItem.setDescription("Crispy salted fries");
            newItem.setPrice(new BigDecimal("4.99"));
            newItem.setAvailable(true);
            newItem.setCategory(primaryCategory);

            mockMvc.perform(post("/api/v1/staff/menu-items")
                            .with(authenticatedUser(staffUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(newItem)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.name", is("French Fries")))
                    .andExpect(jsonPath("$.price", is(4.99)));
        }

        @Test
        @DisplayName("PUT /{id} -> Updates own tenant menu item")
        void updateMenuItem_OwnTenant_Success() throws Exception {
            MenuItem updateDetails = new MenuItem();
            updateDetails.setName("Double Cheeseburger");
            updateDetails.setDescription("Two juicy beef patties");
            updateDetails.setPrice(new BigDecimal("15.99"));
            updateDetails.setAvailable(true);
            updateDetails.setCategory(primaryCategory);

            mockMvc.perform(put("/api/v1/staff/menu-items/" + activePrimaryItem.getId())
                            .with(authenticatedUser(staffUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updateDetails)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name", is("Double Cheeseburger")))
                    .andExpect(jsonPath("$.price", is(15.99)));
        }

        @Test
        @DisplayName("PUT /{id} -> Attempting to update another tenant item returns 404 Not Found")
        void updateMenuItem_OtherTenant_Returns404() throws Exception {
            MenuItem updateDetails = new MenuItem();
            updateDetails.setName("Hijacked Item");
            updateDetails.setDescription("Attempting to overwrite another tenant item");
            updateDetails.setPrice(new BigDecimal("9.99"));
            updateDetails.setAvailable(true);
            updateDetails.setCategory(primaryCategory);

            mockMvc.perform(put("/api/v1/staff/menu-items/" + secondaryTenantItem.getId())
                            .with(authenticatedUser(staffUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updateDetails)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("DELETE /{id} -> Deletes own tenant menu item")
        void deleteMenuItem_OwnTenant_Success() throws Exception {
            mockMvc.perform(delete("/api/v1/staff/menu-items/" + activePrimaryItem.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isNoContent());

            assertFalse(menuItemRepository.existsById(activePrimaryItem.getId()));
        }

        @Test
        @DisplayName("DELETE /{id} -> Attempting to delete another tenant item returns 404 Not Found")
        void deleteMenuItem_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(delete("/api/v1/staff/menu-items/" + secondaryTenantItem.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isNotFound());
        }
    }
}