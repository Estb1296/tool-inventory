package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.service.CategoryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/staff/categories")
public class StaffCategoryController {

    private final CategoryService categoryService;

    public StaffCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    /**
     * Fetch categories for the current staff member's tenant ordered by display sequence.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<Category>> getCategoriesForCurrentRestaurant() {
        return ResponseEntity.ok(categoryService.getCategoriesForCurrentRestaurant());
    }

    /**
     * Fetch a specific category scoped to the current staff member's tenant.
     * Uses findByIdAndRestaurantId to return a 404 if the category exists but belongs to another store.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Category> getCategoryById(@PathVariable Long id) {
        return ResponseEntity.ok(categoryService.getCategoryForCurrentRestaurant(id));
    }

    /**
     * Check if a category name already exists within the tenant before creating/updating.
     */
    @GetMapping("/check-name")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Map<String, Boolean>> checkCategoryNameExists(
            @RequestParam String name,
            @RequestParam Long restaurantId) {
        boolean exists = categoryService.checkCategoryExistsInRestaurant(name, restaurantId);
        return ResponseEntity.ok(Map.of("exists", exists));
    }

    /**
     * Create a new category automatically linked to the logged-in user's restaurant tenant.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Category> createCategory(@RequestBody Category category) {
        Category createdCategory = categoryService.createCategoryForCurrentRestaurant(category);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdCategory);
    }

    /**
     * Update an existing category with tenant ownership validation.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Category> updateCategory(
            @PathVariable Long id,
            @RequestBody Category categoryDetails) {
        Category updatedCategory = categoryService.updateCategory(id, categoryDetails);
        return ResponseEntity.ok(updatedCategory);
    }

    /**
     * Delete a category with tenant ownership validation.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> deleteCategory(@PathVariable Long id) {
        categoryService.deleteCategory(id);
        return ResponseEntity.noContent().build();
    }
}