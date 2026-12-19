package com.restaurant.saas_backend.integration;

import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.MenuItem;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.MenuItemRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class CustomerMenuItemControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    private Restaurant restaurant1;
    private Restaurant restaurant2;
    private Category categoryEntrees;
    private MenuItem itemAvailableBurger;

    @BeforeEach
    void setUp() {
        menuItemRepository.deleteAll();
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
        categoryEntrees = new Category();
        categoryEntrees.setName("Entrees");
        categoryEntrees.setDisplayOrder(1);
        categoryEntrees.setRestaurant(restaurant1);
        categoryEntrees = categoryRepository.save(categoryEntrees);

        Category categoryDrinks = new Category();
        categoryDrinks.setName("Drinks");
        categoryDrinks.setDisplayOrder(2);
        categoryDrinks.setRestaurant(restaurant1);
        categoryDrinks = categoryRepository.save(categoryDrinks);

        // Seed Available Menu Item 1 (Restaurant 1 - Entries)
        itemAvailableBurger = new MenuItem();
        itemAvailableBurger.setName("Truffle Burger");
        itemAvailableBurger.setPrice(new BigDecimal("18.99"));
        itemAvailableBurger.setAvailable(true);
        itemAvailableBurger.setRestaurant(restaurant1);
        itemAvailableBurger.setCategory(categoryEntrees);
        itemAvailableBurger = menuItemRepository.save(itemAvailableBurger);

        // Seed Available Menu Item 2 (Restaurant 1 - Drinks)
        MenuItem itemAvailableFries = new MenuItem();
        itemAvailableFries.setName("Iced Tea");
        itemAvailableFries.setPrice(new BigDecimal("3.50"));
        itemAvailableFries.setAvailable(true);
        itemAvailableFries.setRestaurant(restaurant1);
        itemAvailableFries.setCategory(categoryDrinks);
        menuItemRepository.save(itemAvailableFries);

        // Seed Unavailable Menu Item (Restaurant 1 - Should be excluded by service)
        MenuItem itemUnavailable = new MenuItem();
        itemUnavailable.setName("Seasonal Special (Sold Out)");
        itemUnavailable.setPrice(new BigDecimal("25.00"));
        itemUnavailable.setAvailable(false);
        itemUnavailable.setRestaurant(restaurant1);
        itemUnavailable.setCategory(categoryEntrees);
        menuItemRepository.save(itemUnavailable);

        // Seed Menu Item for Restaurant 2
        Category categoryTacos = new Category();
        categoryTacos.setName("Tacos");
        categoryTacos.setRestaurant(restaurant2);
        categoryTacos = categoryRepository.save(categoryTacos);

        MenuItem itemTaco = new MenuItem();
        itemTaco.setName("Street Taco");
        itemTaco.setPrice(new BigDecimal("4.00"));
        itemTaco.setAvailable(true);
        itemTaco.setRestaurant(restaurant2);
        itemTaco.setCategory(categoryTacos);
        menuItemRepository.save(itemTaco);
    }

    // ============================================
    // PUBLIC READ OPERATIONS
    // ============================================

    @Test
    void getAvailableMenuItems_Success_ReturnsOnlyAvailableItemsForRestaurant() throws Exception {
        mockMvc.perform(get("/api/v1/public/restaurants/{restaurantId}/menu-items", restaurant1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("Truffle Burger", "Iced Tea")))
                .andExpect(jsonPath("$[*].available", everyItem(is(true))));
    }

    @Test
    void getAvailableMenuItems_MultiTenantIsolation_OnlyReturnsStorefrontMenuItems() throws Exception {
        mockMvc.perform(get("/api/v1/public/restaurants/{restaurantId}/menu-items", restaurant2.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Street Taco")));
    }

    @Test
    void getAvailableMenuItemsByCategory_Success_FiltersByRestaurantAndCategory() throws Exception {
        mockMvc.perform(get("/api/v1/public/restaurants/{restaurantId}/menu-items/category/{categoryId}",
                        restaurant1.getId(), categoryEntrees.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(itemAvailableBurger.getId().intValue())))
                .andExpect(jsonPath("$[0].name", is("Truffle Burger")));
    }

    @Test
    void getAvailableMenuItems_EmptyRestaurant_ReturnsEmptyList() throws Exception {
        mockMvc.perform(get("/api/v1/public/restaurants/{restaurantId}/menu-items", 99999L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
