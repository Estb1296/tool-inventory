package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.model.MenuItem;
import com.restaurant.saas_backend.service.MenuItemService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/staff/menu-items")
public class StaffMenuItemController {

    private final MenuItemService menuItemService;

    public StaffMenuItemController(MenuItemService menuItemService) {
        this.menuItemService = menuItemService;
    }

    // ==========================================
    // FULL INVENTORY (ACTIVE + INACTIVE)
    // ==========================================

    /**
     * Fetch full menu (including inactive items) for the current staff member's tenant.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<MenuItem>> getMenuItemsForCurrentRestaurant() {
        return ResponseEntity.ok(menuItemService.getMenuItemsForCurrentRestaurant());
    }

    /**
     * Fetch menu items by category for the current staff member's tenant (includes inactive).
     */
    @GetMapping("/category/{categoryId}")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<MenuItem>> getMenuItemsByCategory(@PathVariable Long categoryId) {
        return ResponseEntity.ok(menuItemService.getMenuItemsForCurrentRestaurantByCategory(categoryId));
    }

    // ==========================================
    // POS REGISTER / ACTIVE ITEMS ONLY
    // ==========================================

    /**
     * Fetch active/available menu items only for the current staff member's tenant.
     */
    @GetMapping("/available")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<MenuItem>> getAvailableMenuItemsForCurrentRestaurant() {
        return ResponseEntity.ok(menuItemService.getAvailableMenuItemsForCurrentRestaurant());
    }

    /**
     * Fetch active/available menu items by category for the current staff member's tenant.
     */
    @GetMapping("/available/category/{categoryId}")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<MenuItem>> getAvailableMenuItemsForCurrentRestaurantByCategory(@PathVariable Long categoryId) {
        return ResponseEntity.ok(menuItemService.getAvailableMenuItemsForCurrentRestaurantByCategory(categoryId));
    }

    // ==========================================
    // SINGLE ITEM LOOKUP
    // ==========================================

    /**
     * Fetch a specific menu item by ID (performs implicit tenant validation in service).
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<MenuItem> getMenuItemById(@PathVariable Long id) {
        return ResponseEntity.ok(menuItemService.getMenuItemById(id));
    }

    // ==========================================
    // C.R.U.D. MANAGEMENT (WRITE OPERATIONS)
    // ==========================================

    /**
     * Create a new menu item bound to the logged-in user's restaurant tenant.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<MenuItem> createMenuItem(@RequestBody MenuItem menuItem) {
        MenuItem createdItem = menuItemService.createMenuItemForCurrentRestaurant(menuItem);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdItem);
    }

    /**
     * Update an existing menu item with tenant ownership validation.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<MenuItem> updateMenuItem(
            @PathVariable Long id,
            @RequestBody MenuItem menuItemDetails) {
        MenuItem updatedItem = menuItemService.updateMenuItem(id, menuItemDetails);
        return ResponseEntity.ok(updatedItem);
    }

    /**
     * Delete a menu item with tenant ownership validation.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> deleteMenuItem(@PathVariable Long id) {
        menuItemService.deleteMenuItem(id);
        return ResponseEntity.noContent().build();
    }
}