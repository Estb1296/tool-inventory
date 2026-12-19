package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.model.MenuItem;
import com.restaurant.saas_backend.service.MenuItemService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/public/restaurants/{restaurantId}/menu-items")
public class CustomerMenuItemController {

    private final MenuItemService menuItemService;

    public CustomerMenuItemController(MenuItemService menuItemService) {
        this.menuItemService = menuItemService;
    }

    /**
     * Fetch all available (active) menu items for a specific restaurant.
     */
    @GetMapping
    public ResponseEntity<List<MenuItem>> getAvailableMenuItems(@PathVariable Long restaurantId) {
        return ResponseEntity.ok(menuItemService.getAvailableMenuItemsByRestaurant(restaurantId));
    }

    /**
     * Fetch available menu items filtered by category for a specific restaurant.
     */
    @GetMapping("/category/{categoryId}")
    public ResponseEntity<List<MenuItem>> getAvailableMenuItemsByCategory(
            @PathVariable Long restaurantId,
            @PathVariable Long categoryId) {
        return ResponseEntity.ok(menuItemService.getAvailableMenuItemsByRestaurantAndCategory(restaurantId, categoryId));
    }
}
