package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.dto.CreateTenantRequest;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.util.List;

@Service
@Transactional
public class RestaurantService {

    private final RestaurantRepository restaurantRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public RestaurantService(RestaurantRepository restaurantRepository,
                             UserRepository userRepository,
                             PasswordEncoder passwordEncoder) {
        this.restaurantRepository = restaurantRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ==========================================
    // AUTHENTICATION & TENANT HELPERS
    // ==========================================

    private User getCurrentAuthenticatedUser() {
        String currentEmail = SecurityUtils.getCurrentUsername()
                .orElseThrow(() -> new IllegalStateException("No authenticated user found in security context"));

        return userRepository.findByEmail(currentEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentEmail));
    }

    public Long getCurrentUserRestaurantId() {
        User currentUser = getCurrentAuthenticatedUser();
        if (currentUser.getRestaurant() == null) {
            throw new IllegalStateException("Authenticated user is not assigned to any restaurant tenant.");
        }
        return currentUser.getRestaurant().getId();
    }

    private void validateTenantAccessOrAdmin(Long requestedRestaurantId) {
        boolean isSuperAdmin = isSuperAdmin();

        if (isSuperAdmin) {
            return;
        }

        Long authenticatedRestaurantId = getCurrentUserRestaurantId();
        if (!authenticatedRestaurantId.equals(requestedRestaurantId)) {
            throw new AccessDeniedException("Unauthorized access to restaurant id: " + requestedRestaurantId);
        }
    }

    private boolean isSuperAdmin() {
        User currentUser = getCurrentAuthenticatedUser();

        return currentUser.getRole() != null &&
                (currentUser.getRole() == Role.SUPER_ADMIN ||
                        currentUser.getRole() == Role.ROLE_SUPER_ADMIN ||
                        "SUPER_ADMIN".equalsIgnoreCase(currentUser.getRole().name()) ||
                        "ROLE_SUPER_ADMIN".equalsIgnoreCase(currentUser.getRole().name()));
    }

    private void validatePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw new InvalidInputException(fieldName + " must be a positive number");
        }
    }

    // ==========================================
    // 1. PUBLIC / ONBOARDING FLOWS
    // ==========================================

    /**
     * Atomically onboards a new client restaurant tenant and provisions
     * the initial RESTAURANT_ADMIN user account.
     */
    @Transactional
    public Restaurant onboardNewTenant(CreateTenantRequest request) {
        if (request == null) {
            throw new InvalidInputException("Onboarding details cannot be null");
        }

        String sanitizedSlug = request.getSlug().toLowerCase().trim();
        String sanitizedEmail = request.getOwnerEmail().toLowerCase().trim();

        // 1. Check slug uniqueness
        if (restaurantRepository.existsBySlug(sanitizedSlug)) {
            throw new InvalidInputException("Slug '" + sanitizedSlug + "' is already taken.");
        }

        // 2. Save Restaurant Entity
        Restaurant restaurant = new Restaurant();
        restaurant.setName(request.getName().trim());
        restaurant.setSlug(sanitizedSlug);
        restaurant.setEmail(sanitizedEmail);
        restaurant.setOwnerEmail(sanitizedEmail);
        restaurant.setStatus("ACTIVE");
        restaurant.setSubscriptionStatus("ACTIVE");
        restaurant.setThemeId(request.getInitialThemeId() != null ? request.getInitialThemeId() : "modern_minimal");

        Restaurant savedRestaurant = restaurantRepository.save(restaurant);

        // 3. Create Owner Account
        if (!userRepository.existsByEmail(sanitizedEmail)) {
            User owner = new User();
            owner.setEmail(sanitizedEmail);
            owner.setPasswordHash(passwordEncoder.encode("Welcome123!"));
            owner.setRole(Role.ROLE_RESTAURANT_ADMIN);
            owner.setRestaurant(savedRestaurant);

            String fullName = request.getOwnerFullName() != null ? request.getOwnerFullName().trim() : "Business Owner";
            String[] names = fullName.split(" ", 2);
            owner.setFirstName(names[0]);
            owner.setLastName(names.length > 1 ? names[1] : "");

            userRepository.save(owner);
        }

        return savedRestaurant;
    }

    public Restaurant createRestaurant(Restaurant newRestaurant) {
        if (newRestaurant == null) {
            throw new InvalidInputException("Restaurant details cannot be null");
        }
        if (newRestaurant.getName() == null || newRestaurant.getName().trim().isEmpty()) {
            throw new InvalidInputException("Restaurant name is required");
        }
        if (newRestaurant.getEmail() == null || newRestaurant.getEmail().trim().isEmpty()) {
            throw new InvalidInputException("Restaurant email is required");
        }

        String sanitizedEmail = newRestaurant.getEmail().trim().toLowerCase();

        if (restaurantRepository.existsByEmail(sanitizedEmail)) {
            throw new InvalidInputException("A restaurant is already registered with email: " + sanitizedEmail);
        }

        newRestaurant.setEmail(sanitizedEmail);

        if (newRestaurant.getSubscriptionStatus() == null || newRestaurant.getSubscriptionStatus().trim().isEmpty()) {
            newRestaurant.setSubscriptionStatus("TRIAL");
        } else {
            newRestaurant.setSubscriptionStatus(newRestaurant.getSubscriptionStatus().trim().toUpperCase());
        }

        return restaurantRepository.save(newRestaurant);
    }

    @Transactional(readOnly = true)
    public boolean checkEmailAvailability(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new InvalidInputException("Email cannot be null or empty");
        }
        return !restaurantRepository.existsByEmail(email.trim().toLowerCase());
    }

    // ==========================================
    // 2. STORE STAFF / IMPLICIT TENANT FLOWS
    // ==========================================

    @Transactional(readOnly = true)
    public Restaurant getCurrentRestaurantProfile() {
        Long restaurantId = getCurrentUserRestaurantId();
        return restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found with id: " + restaurantId));
    }

    public Restaurant updateCurrentRestaurantProfile(Restaurant updateDetails) {
        getCurrentUserRestaurantId();
        Restaurant existing = getCurrentRestaurantProfile();

        if (updateDetails.getName() != null && !updateDetails.getName().trim().isEmpty()) {
            existing.setName(updateDetails.getName().trim());
        }
        if (updateDetails.getPhone() != null) {
            existing.setPhone(updateDetails.getPhone().trim());
        }
        if (updateDetails.getAddress() != null) {
            existing.setAddress(updateDetails.getAddress().trim());
        }

        return restaurantRepository.save(existing);
    }

    // ==========================================
    // 3. ADMIN / EXPLICIT TENANT FLOWS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Restaurant> getAllRestaurants() {
        return restaurantRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Restaurant getRestaurantById(Long restaurantId) {
        validatePositiveId(restaurantId, "Restaurant ID");
        validateTenantAccessOrAdmin(restaurantId);

        return restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found with id: " + restaurantId));
    }

    @Transactional(readOnly = true)
    public Restaurant getRestaurantByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new InvalidInputException("Email cannot be null or empty");
        }

        Restaurant restaurant = restaurantRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found with email: " + email));

        validateTenantAccessOrAdmin(restaurant.getId());
        return restaurant;
    }

    @Transactional(readOnly = true)
    public List<Restaurant> getRestaurantsByOwner(Long ownerId) {
        validatePositiveId(ownerId, "Owner ID");

        User currentUser = getCurrentAuthenticatedUser();

        boolean isSuperAdmin = currentUser.getRole() != null &&
                (currentUser.getRole() == Role.SUPER_ADMIN ||
                        currentUser.getRole() == Role.ROLE_SUPER_ADMIN ||
                        "SUPER_ADMIN".equalsIgnoreCase(currentUser.getRole().name()) ||
                        "ROLE_SUPER_ADMIN".equalsIgnoreCase(currentUser.getRole().name()));

        if (!isSuperAdmin && !currentUser.getId().equals(ownerId)) {
            throw new AccessDeniedException("Unauthorized access to owner records for id: " + ownerId);
        }

        List<Restaurant> restaurants = restaurantRepository.findByOwnerId(ownerId);
        if (restaurants.isEmpty()) {
            throw new ResourceNotFoundException("No restaurants found for owner id: " + ownerId);
        }

        return restaurants;
    }

    @Transactional(readOnly = true)
    public List<Restaurant> getRestaurantsBySubscriptionStatus(String status) {
        boolean isSuperAdmin = isIsSuperAdmin(status);

        if (!isSuperAdmin) {
            throw new AccessDeniedException("Only platform administrators can filter restaurants by subscription status.");
        }

        List<Restaurant> restaurants = restaurantRepository.findBySubscriptionStatus(status.trim().toUpperCase());
        if (restaurants.isEmpty()) {
            throw new ResourceNotFoundException("No restaurants found with subscription status: " + status);
        }

        return restaurants;
    }

    private boolean isIsSuperAdmin(String status) {
        if (status == null || status.trim().isEmpty()) {
            throw new InvalidInputException("Subscription status cannot be null or empty");
        }

        User currentUser = getCurrentAuthenticatedUser();

        return currentUser.getRole() != null &&
                (currentUser.getRole() == Role.SUPER_ADMIN ||
                        currentUser.getRole() == Role.ROLE_SUPER_ADMIN ||
                        "SUPER_ADMIN".equalsIgnoreCase(currentUser.getRole().name()) ||
                        "ROLE_SUPER_ADMIN".equalsIgnoreCase(currentUser.getRole().name()));
    }

    public Restaurant updateSubscriptionStatus(Long restaurantId, String status) {
        validatePositiveId(restaurantId, "Restaurant ID");
        if (status == null || status.trim().isEmpty()) {
            throw new InvalidInputException("Status cannot be empty");
        }

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found with id: " + restaurantId));

        restaurant.setSubscriptionStatus(status.trim().toUpperCase());
        return restaurantRepository.save(restaurant);
    }
    @Transactional(readOnly = true)
    public Restaurant getRestaurantBySlug(String slug) {
        if (slug == null || slug.trim().isEmpty()) {
            throw new InvalidInputException("Slug cannot be empty");
        }
        return restaurantRepository.findBySlugWithMenu(slug.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("No restaurant found with slug: " + slug));
    }
}