package com.restaurant.saas_backend.integration;

import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class CustomerCategoryControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    private Restaurant restaurant1;
    private Restaurant restaurant2;
    private Category category1;
    private Category category2;

    @BeforeEach
    void setUp() {
        categoryRepository.deleteAll();
        restaurantRepository.deleteAll();

        // Seed Restaurant 1
        restaurant1 = new Restaurant();
        restaurant1.setName("Bistro One");
        restaurant1.setEmail("bistro1@test.com");
        restaurant1 = restaurantRepository.save(restaurant1);

        // Seed Restaurant 2
        restaurant2 = new Restaurant();
        restaurant2.setName("Taco Haven");
        restaurant2.setEmail("tacohaven@test.com");
        restaurant2 = restaurantRepository.save(restaurant2);

        // Seed Categories for Restaurant 1
        category1 = new Category();
        category1.setName("Appetizers");
        category1.setDisplayOrder(1);
        category1.setRestaurant(restaurant1);
        category1 = categoryRepository.save(category1);

        category2 = new Category();
        category2.setName("Main Course");
        category2.setDisplayOrder(2);
        category2.setRestaurant(restaurant1);
        category2 = categoryRepository.save(category2);

        // Seed Category for Restaurant 2
        Category category3 = new Category();
        category3.setName("Tacos");
        category3.setDisplayOrder(1);
        category3.setRestaurant(restaurant2);
        categoryRepository.save(category3);
    }

    // ============================================
    // PUBLIC READ OPERATIONS
    // ============================================

    @Test
    void getCategoriesForStorefront_Success_UnauthenticatedAccessAllowed() throws Exception {
        mockMvc.perform(get("/api/v1/public/restaurants/{restaurantId}/categories", restaurant1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is(category1.getId().intValue())))
                .andExpect(jsonPath("$[0].name", is("Appetizers")))
                .andExpect(jsonPath("$[1].id", is(category2.getId().intValue())))
                .andExpect(jsonPath("$[1].name", is("Main Course")));
    }

    @Test
    void getCategoriesForStorefront_MultiTenantIsolation_OnlyReturnsStorefrontCategories() throws Exception {
        mockMvc.perform(get("/api/v1/public/restaurants/{restaurantId}/categories", restaurant2.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Tacos")));
    }

    @Test
    void getCategoriesForStorefront_EmptyRestaurant_ReturnsEmptyList() throws Exception {
        mockMvc.perform(get("/api/v1/public/restaurants/{restaurantId}/categories", 99999L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
