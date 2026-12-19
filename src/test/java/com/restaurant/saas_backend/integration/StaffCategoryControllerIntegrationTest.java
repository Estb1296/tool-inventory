package com.restaurant.saas_backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.CustomUserDetailsService.CustomUserDetails;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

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

public class StaffCategoryControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Restaurant primaryRestaurant;

    private User staffUser;
    private User customerUser;

    private Category primaryCategory;
    private Category secondaryCategory;

    @BeforeEach
    void setUp() {
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // 1. Setup Primary Tenant
        primaryRestaurant = new Restaurant();
        primaryRestaurant.setName("Gourmet Kitchen");
        primaryRestaurant.setEmail("contact@gourmetkitchen.com");
        primaryRestaurant.setPhone("1234567890");
        primaryRestaurant.setAddress("123 Main St");
        primaryRestaurant.setSubscriptionStatus("ACTIVE");
        primaryRestaurant = restaurantRepository.save(primaryRestaurant);

        // 2. Setup Secondary Tenant for Cross-Tenant Isolation Testing
        Restaurant secondaryRestaurant = new Restaurant();
        secondaryRestaurant.setName("Bistro Central");
        secondaryRestaurant.setEmail("info@bistrocentral.com");
        secondaryRestaurant.setPhone("9876543210");
        secondaryRestaurant.setAddress("456 Market St");
        secondaryRestaurant.setSubscriptionStatus("ACTIVE");
        secondaryRestaurant = restaurantRepository.save(secondaryRestaurant);

        // 3. Setup Authenticated Users
        User adminUser = createUser("admin@gourmetkitchen.com", Role.ROLE_RESTAURANT_ADMIN, primaryRestaurant);
        staffUser = createUser("staff@gourmetkitchen.com", Role.ROLE_STAFF, primaryRestaurant);
        customerUser = createUser("customer@domain.com", Role.ROLE_CUSTOMER, primaryRestaurant);

        primaryRestaurant.setOwnerId(adminUser.getId());
        primaryRestaurant = restaurantRepository.save(primaryRestaurant);

        // 4. Setup Sample Categories
        primaryCategory = createCategory("Appetizers", primaryRestaurant);
        secondaryCategory = createCategory("Foreign Category", secondaryRestaurant);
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
    // 1. GET /api/v1/staff/categories
    // ==========================================

    @Nested
    @DisplayName("GET /api/v1/staff/categories - Fetch Tenant Categories")
    class GetCategoriesTests {

        @Test
        @DisplayName("When unauthenticated -> Returns 401 Unauthorized")
        void getCategories_Unauthenticated_Returns401() throws Exception {
            mockMvc.perform(get("/api/v1/staff/categories"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("When role is CUSTOMER -> Returns 403 Forbidden")
        void getCategories_CustomerRole_Returns403() throws Exception {
            mockMvc.perform(get("/api/v1/staff/categories")
                            .with(authenticatedUser(customerUser)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("When role is STAFF -> Returns only primary tenant categories")
        void getCategories_StaffRole_Success() throws Exception {
            mockMvc.perform(get("/api/v1/staff/categories")
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].name", is("Appetizers")));
        }
    }

    // ==========================================
    // 2. GET /api/v1/staff/categories/{id}
    // ==========================================

    @Nested
    @DisplayName("GET /api/v1/staff/categories/{id} - Fetch Category By ID")
    class GetCategoryByIdTests {

        @Test
        @DisplayName("When fetching own tenant category -> Returns 200 OK")
        void getCategoryById_OwnTenant_ReturnsCategory() throws Exception {
            mockMvc.perform(get("/api/v1/staff/categories/" + primaryCategory.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(primaryCategory.getId().intValue())))
                    .andExpect(jsonPath("$.name", is("Appetizers")));
        }

        @Test
        @DisplayName("When fetching another tenant category -> Returns 404 Not Found")
        void getCategoryById_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(get("/api/v1/staff/categories/" + secondaryCategory.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isNotFound());
        }
    }

    // ==========================================
    // 3. GET /api/v1/staff/categories/check-name
    // ==========================================

    @Nested
    @DisplayName("GET /api/v1/staff/categories/check-name - Check Name Existence")
    class CheckCategoryNameTests {

        @Test
        @DisplayName("When name exists in tenant -> Returns true")
        void checkName_Exists_ReturnsTrue() throws Exception {
            mockMvc.perform(get("/api/v1/staff/categories/check-name")
                            .param("name", "Appetizers")
                            .param("restaurantId", primaryRestaurant.getId().toString())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exists", is(true)));
        }

        @Test
        @DisplayName("When name does not exist in tenant -> Returns false")
        void checkName_DoesNotExist_ReturnsFalse() throws Exception {
            mockMvc.perform(get("/api/v1/staff/categories/check-name")
                            .param("name", "Desserts")
                            .param("restaurantId", primaryRestaurant.getId().toString())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exists", is(false)));
        }
    }

    // ==========================================
    // 4. POST /api/v1/staff/categories
    // ==========================================

    @Nested
    @DisplayName("POST /api/v1/staff/categories - Create Category")
    class CreateCategoryTests {

        @Test
        @DisplayName("When authenticated as STAFF -> Creates category bound to current tenant")
        void createCategory_StaffRole_Success() throws Exception {
            Category newCategory = new Category();
            newCategory.setName("Beverages");
            newCategory.setDisplayOrder(2);

            mockMvc.perform(post("/api/v1/staff/categories")
                            .with(authenticatedUser(staffUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(newCategory)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.name", is("Beverages")))
                    .andExpect(jsonPath("$.displayOrder", is(2)));

            // Database Assertion
            List<Category> categories = categoryRepository.findByRestaurantId(primaryRestaurant.getId());
            Assertions.assertEquals(2, categories.size());
        }
    }

    // ==========================================
    // 5. PUT /api/v1/staff/categories/{id}
    // ==========================================

    @Nested
    @DisplayName("PUT /api/v1/staff/categories/{id} - Update Category")
    class UpdateCategoryTests {

        @Test
        @DisplayName("When updating own tenant category -> Returns 200 OK")
        void updateCategory_OwnTenant_Success() throws Exception {
            Category updateDetails = new Category();
            updateDetails.setName("Starters & Snacks");
            updateDetails.setDisplayOrder(1);

            mockMvc.perform(put("/api/v1/staff/categories/" + primaryCategory.getId())
                            .with(authenticatedUser(staffUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updateDetails)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name", is("Starters & Snacks")));
        }

        @Test
        @DisplayName("When updating another tenant category -> Returns 404 Not Found")
        void updateCategory_OtherTenant_Returns404() throws Exception {
            Category updateDetails = new Category();
            updateDetails.setName("Hijacked Category");

            mockMvc.perform(put("/api/v1/staff/categories/" + secondaryCategory.getId())
                            .with(authenticatedUser(staffUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updateDetails)))
                    .andExpect(status().isNotFound());
        }
    }

    // ==========================================
    // 6. DELETE /api/v1/staff/categories/{id}
    // ==========================================

    @Nested
    @DisplayName("DELETE /api/v1/staff/categories/{id} - Delete Category")
    class DeleteCategoryTests {

        @Test
        @DisplayName("When deleting own tenant category -> Returns 204 No Content")
        void deleteCategory_OwnTenant_Success() throws Exception {
            mockMvc.perform(delete("/api/v1/staff/categories/" + primaryCategory.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isNoContent());

            assertFalse(categoryRepository.existsById(primaryCategory.getId()));
        }

        @Test
        @DisplayName("When deleting another tenant category -> Returns 404 Not Found")
        void deleteCategory_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(delete("/api/v1/staff/categories/" + secondaryCategory.getId())
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isNotFound());
        }
    }
}
