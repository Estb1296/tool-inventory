package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.dto.CreateTenantRequest;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.service.RestaurantService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/tenants")
public class RestaurantController {

    private final RestaurantService restaurantService;

    public RestaurantController(RestaurantService restaurantService) {
        this.restaurantService = restaurantService;
    }

    // ==========================================
    // 1. PUBLIC / ONBOARDING ENDPOINTS
    // ==========================================

    /**
     * Super Admin onboarding endpoint for atomic tenant provisioning.
     * Expects CreateTenantRequest payload from the admin dashboard modal.
     */
    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Restaurant> onboardTenant(@Valid @RequestBody CreateTenantRequest request) {
        Restaurant createdRestaurant = restaurantService.onboardNewTenant(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdRestaurant);
    }

    /**
     * Public endpoint for self-serve registration/onboarding.
     */
    @PostMapping("/public/onboard")
    public ResponseEntity<Restaurant> createRestaurant(@RequestBody Restaurant restaurant) {
        Restaurant createdRestaurant = restaurantService.createRestaurant(restaurant);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdRestaurant);
    }

    /**
     * Public availability check for email uniqueness during registration.
     */
    @GetMapping("/check-email")
    public ResponseEntity<Map<String, Boolean>> checkEmailAvailability(@RequestParam String email) {
        boolean isAvailable = restaurantService.checkEmailAvailability(email);
        return ResponseEntity.ok(Map.of("available", isAvailable));
    }

    // ==========================================
    // 2. IMPLICIT TENANT ENDPOINTS (STORE STAFF / ADMIN)
    // ==========================================

    /**
     * Store staff/owner endpoint to fetch profile details of their active restaurant tenant.
     * Tenant ID is resolved implicitly from the JWT/SecurityContext.
     */
    @GetMapping("/me")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Restaurant> getCurrentRestaurantProfile() {
        return ResponseEntity.ok(restaurantService.getCurrentRestaurantProfile());
    }

    /**
     * Store owner/admin endpoint to update their store details (name, phone, address).
     */
    @PutMapping("/me")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Restaurant> updateCurrentRestaurantProfile(@RequestBody Restaurant updateDetails) {
        return ResponseEntity.ok(restaurantService.updateCurrentRestaurantProfile(updateDetails));
    }

    // ==========================================
    // 3. EXPLICIT / PLATFORM ADMIN ENDPOINTS
    // ==========================================

    /**
     * Platform endpoint to list all registered tenant accounts across the application.
     * Matches GET /api/v1/admin/tenants called by the React Super Admin Portal.
     */
    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<Restaurant>> getAllRestaurants() {
        return ResponseEntity.ok(restaurantService.getAllRestaurants());
    }

    /**
     * Fetch a specific restaurant by ID. Tenant access validation executes inside service.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Restaurant> getRestaurantById(@PathVariable Long id) {
        return ResponseEntity.ok(restaurantService.getRestaurantById(id));
    }

    /**
     * Fetch restaurant profile by registered email address.
     */
    @GetMapping("/by-email")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Restaurant> getRestaurantByEmail(@RequestParam String email) {
        return ResponseEntity.ok(restaurantService.getRestaurantByEmail(email));
    }

    /**
     * Fetch all restaurants associated with a specific owner user ID.
     */
    @GetMapping("/owner/{ownerId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<Restaurant>> getRestaurantsByOwner(@PathVariable Long ownerId) {
        return ResponseEntity.ok(restaurantService.getRestaurantsByOwner(ownerId));
    }

    /**
     * Filter tenants by subscription status (TRIAL, ACTIVE, CANCELLED).
     */
    @GetMapping("/status/{status}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<Restaurant>> getRestaurantsBySubscriptionStatus(@PathVariable String status) {
        return ResponseEntity.ok(restaurantService.getRestaurantsBySubscriptionStatus(status));
    }

    /**
     * Super Admin endpoint to upgrade, downgrade, or cancel a tenant's subscription status.
     */
    @PatchMapping("/{id}/subscription")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Restaurant> updateSubscriptionStatus(
            @PathVariable Long id,
            @RequestParam String status) {
        return ResponseEntity.ok(restaurantService.updateSubscriptionStatus(id, status));
    }
    /**
     * Public endpoint for customer storefronts.
     * Fetches tenant details, menu items, and categories by store slug.
     */
    @GetMapping("/public/slug/{slug}")
    public ResponseEntity<Restaurant> getRestaurantBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(restaurantService.getRestaurantBySlug(slug));
    }

}