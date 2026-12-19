package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.service.CategoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/categories")
public class AdminCategoryController {

    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    // ============================================
    // ADMIN ONLY - Get all categories for ANY restaurant
    // Used when: Setting up new business menu, viewing any restaurant's categories
    // ============================================

    /**
     * Get ALL categories for a specific restaurant (admin setting up menu)
     * Admin explicitly provides restaurantId
     */
    @GetMapping("/restaurant/{restaurantId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<Category>> getCategoriesForRestaurant(
            @PathVariable Long restaurantId) {
        return ResponseEntity.ok(categoryService.getCategoriesByRestaurant(restaurantId));
    }

    /**
     * Get specific category for a restaurant (admin editing menu item)
     * Admin explicitly provides both categoryId and restaurantId
     */
    @GetMapping("/restaurant/{restaurantId}/category/{categoryId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Category> getCategoryByIdAndRestaurant(
            @PathVariable Long restaurantId,
            @PathVariable Long categoryId) {
        return ResponseEntity.ok(categoryService.getCategoryByIdAndRestaurant(categoryId, restaurantId));
    }

    /**
     * Check if category name exists in restaurant (before creating new category)
     * Used when: Admin adding new category to restaurant's menu
     */
    @GetMapping("/restaurant/{restaurantId}/check-name")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Map<String, Boolean>> checkCategoryNameExists(
            @PathVariable Long restaurantId,
            @RequestParam String name) {
        boolean exists = categoryService.checkCategoryExistsInRestaurant(name, restaurantId);
        return ResponseEntity.ok(Map.of("exists", exists));
    }
}
