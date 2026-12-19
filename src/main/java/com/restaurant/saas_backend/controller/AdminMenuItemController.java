package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.model.MenuItem;
import com.restaurant.saas_backend.service.MenuItemService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/menu-items")
public class AdminMenuItemController {

    private final MenuItemService menuItemService;

    public AdminMenuItemController(MenuItemService menuItemService) {
        this.menuItemService = menuItemService;
    }

    // ============================================
    // READ OPERATIONS (ADMIN / SUPER ADMIN)
    // ============================================

    /**
     * Get ALL menu items (including inactive) for a specific restaurant
     */
    @GetMapping("/restaurant/{restaurantId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<MenuItem>> getMenuItemsForRestaurant(
            @PathVariable Long restaurantId) {
        return ResponseEntity.ok(menuItemService.getMenuItemsByRestaurant(restaurantId));
    }

    /**
     * Get menu items by category for ANY restaurant
     */
    @GetMapping("/restaurant/{restaurantId}/category/{categoryId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<MenuItem>> getMenuItemsByRestaurantAndCategory(
            @PathVariable Long restaurantId,
            @PathVariable Long categoryId) {
        return ResponseEntity.ok(menuItemService.getMenuItemsByRestaurantAndCategory(restaurantId, categoryId));
    }

    /**
     * Get ONLY available menu items for a restaurant
     */
    @GetMapping("/restaurant/{restaurantId}/available")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<MenuItem>> getAvailableMenuItemsForRestaurant(
            @PathVariable Long restaurantId) {
        return ResponseEntity.ok(menuItemService.getAvailableMenuItemsByRestaurant(restaurantId));
    }

    /**
     * Get available menu items by category for ANY restaurant
     */
    @GetMapping("/restaurant/{restaurantId}/available/category/{categoryId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<MenuItem>> getAvailableMenuItemsByRestaurantAndCategory(
            @PathVariable Long restaurantId,
            @PathVariable Long categoryId) {
        return ResponseEntity.ok(menuItemService.getAvailableMenuItemsByRestaurantAndCategory(restaurantId, categoryId));
    }

    /**
     * Get specific menu item by ID for any restaurant
     */
    @GetMapping("/{menuItemId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<MenuItem> getMenuItemById(
            @PathVariable Long menuItemId) {
        return ResponseEntity.ok(menuItemService.getMenuItemById(menuItemId));
    }

    // ============================================
    // CUD WRITE OPERATIONS (ADMIN / SUPER ADMIN)
    // ============================================

    /**
     * Create a new menu item explicitly under a specific restaurant
     * Used when: Admin/Super Admin is setting up or building demo menus for a client
     */
    @PostMapping("/restaurant/{restaurantId}/category/{categoryId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<MenuItem> createMenuItemForRestaurant(
            @PathVariable Long restaurantId,
            @PathVariable Long categoryId,
            @RequestBody MenuItem menuItem) {
        MenuItem createdItem = menuItemService.createMenuItemForRestaurant(restaurantId, categoryId, menuItem);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdItem);
    }

    /**
     * Update an existing menu item for a specific restaurant
     * Used when: Admin/Super Admin is tweaking demo menu items or managing restaurant catalog
     */
    @PutMapping("/{menuItemId}/restaurant/{restaurantId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<MenuItem> updateMenuItemForRestaurant(
            @PathVariable Long menuItemId,
            @PathVariable Long restaurantId,
            @RequestBody MenuItem menuItemDetails) {
        MenuItem updatedItem = menuItemService.updateMenuItemForRestaurant(menuItemId, restaurantId, menuItemDetails);
        return ResponseEntity.ok(updatedItem);
    }

    /**
     * Delete (or soft-delete) a menu item for a specific restaurant
     */
    @DeleteMapping("/{menuItemId}/restaurant/{restaurantId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> deleteMenuItemForRestaurant(
            @PathVariable Long menuItemId,
            @PathVariable Long restaurantId) {
        menuItemService.deleteMenuItemForRestaurant(menuItemId, restaurantId);
        return ResponseEntity.noContent().build();
    }
}