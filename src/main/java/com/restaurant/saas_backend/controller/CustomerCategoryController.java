package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.service.CategoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/public/restaurants/{restaurantId}/categories")
public class CustomerCategoryController {

    private final CategoryService categoryService;

    public CustomerCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    /**
     * Public endpoint to fetch menu categories ordered by display position for a specific store.
     */
    @GetMapping
    public ResponseEntity<List<Category>> getCategoriesForStorefront(@PathVariable Long restaurantId) {
        return ResponseEntity.ok(categoryService.getCategoriesByRestaurantOrdered(restaurantId));
    }
}
