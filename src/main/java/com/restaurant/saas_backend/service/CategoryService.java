package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final RestaurantRepository restaurantRepository;
    private final RestaurantService restaurantService;

    public CategoryService(CategoryRepository categoryRepository,
                           UserRepository userRepository,
                           RestaurantRepository restaurantRepository,RestaurantService restaurantService) {
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.restaurantRepository = restaurantRepository;
        this.restaurantService = restaurantService;
    }

    // ==========================================
    // AUTHENTICATION & TENANT SECURITY HELPERS
    // ==========================================

    private User getCurrentAuthenticatedUser() {
        String currentEmail = SecurityUtils.getCurrentUsername()
                .orElseThrow(() -> new IllegalStateException("No authenticated user found"));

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

    private void validateTenantAccess(Long requestedRestaurantId) {
        Long authenticatedRestaurantId = getCurrentUserRestaurantId();
        if (!authenticatedRestaurantId.equals(requestedRestaurantId)) {
            throw new AccessDeniedException("Unauthorized access to restaurant id: " + requestedRestaurantId);
        }
    }

    // ==========================================
    // IMPLICIT TENANT READ METHODS (STAFF / STOREFRONT)
    // ==========================================

    // Fetch categories ordered by display position for the current user's restaurant
    public List<Category> getCategoriesForCurrentRestaurant() {
        Long restaurantId = getCurrentUserRestaurantId();
        return categoryRepository.findByRestaurantIdOrderByDisplayOrderAsc(restaurantId);
    }

    // IMPLICIT TENANT: Fetch single category scoped to the logged-in staff member's restaurant
    public Category getCategoryForCurrentRestaurant(Long categoryId) {
        if (categoryId == null || categoryId <= 0) {
            throw new InvalidInputException("Category ID must be a positive number");
        }

        Long currentRestaurantId = getCurrentUserRestaurantId();

        return categoryRepository.findByIdAndRestaurantId(categoryId, currentRestaurantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category not found with id: " + categoryId + " for your restaurant"));
    }

    // ==========================================
    // EXPLICIT TENANT READ METHODS
    // ==========================================

    public List<Category> getCategoriesByRestaurant(Long restaurantId) {
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }

        validateTenantAccess(restaurantId);
        return categoryRepository.findByRestaurantId(restaurantId);
    }

    public List<Category> getCategoriesByRestaurantOrdered(Long restaurantId) {
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }

        return categoryRepository.findByRestaurantIdOrderByDisplayOrderAsc(restaurantId);
    }

    // EXPLICIT TENANT: Fetch single category with tenant validation
    public Category getCategoryByIdAndRestaurant(Long categoryId, Long restaurantId) {
        if (categoryId == null || categoryId <= 0) {
            throw new InvalidInputException("Category ID must be a positive number");
        }
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }

        validateTenantAccess(restaurantId);

        return categoryRepository.findByIdAndRestaurantId(categoryId, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category not found with id: " + categoryId + " for restaurant id: " + restaurantId));
    }

    public boolean checkCategoryExistsInRestaurant(String name, Long restaurantId) {
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidInputException("Category name cannot be null or empty");
        }
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }

        return categoryRepository.existsByNameAndRestaurantId(name.trim(), restaurantId);
    }

    // ==========================================
    // STAFF / ADMIN C.R.U.D. (TENANT PROTECTED)
    // ==========================================

    // Create Category (Auto-binds to authenticated staff user's restaurant tenant)
    public Category createCategoryForCurrentRestaurant(Category category) {
        if (category == null || category.getName() == null || category.getName().trim().isEmpty()) {
            throw new InvalidInputException("Category name is required");
        }

        Long restaurantId = getCurrentUserRestaurantId();

        if (checkCategoryExistsInRestaurant(category.getName(), restaurantId)) {
            throw new InvalidInputException("A category with this name already exists for your restaurant");
        }

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found with id: " + restaurantId));

        category.setRestaurant(restaurant);
        return categoryRepository.save(category);
    }

    // Update Category (Tenant Boundary Enforced)
    public Category updateCategory(Long categoryId, Category updatedDetails) {
        if (categoryId == null || categoryId <= 0) {
            throw new InvalidInputException("Category ID must be a positive number");
        }
        if (updatedDetails == null || updatedDetails.getName() == null || updatedDetails.getName().trim().isEmpty()) {
            throw new InvalidInputException("Category name is required");
        }

        Long currentTenantId = restaurantService.getCurrentUserRestaurantId();

        Category category = categoryRepository.findByIdAndRestaurantId(categoryId, currentTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + categoryId));



        category.setName(updatedDetails.getName().trim());
        category.setDescription(updatedDetails.getDescription());

        return categoryRepository.save(category);
    }

    // Delete Category (Tenant Boundary Enforced)
    @Transactional
    public void deleteCategory(Long id) {
        Long currentTenantId = restaurantService.getCurrentUserRestaurantId();

        // Query both ID AND tenant ID together
        Category category = categoryRepository.findByIdAndRestaurantId(id, currentTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id)); // Triggers 404

        categoryRepository.delete(category);
    }
}