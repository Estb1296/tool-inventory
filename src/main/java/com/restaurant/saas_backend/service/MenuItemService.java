package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.MenuItem;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.MenuItemRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class MenuItemService {

    private final MenuItemRepository menuItemRepository;
    private final UserRepository userRepository;
    private final RestaurantRepository restaurantRepository;
    private final CategoryRepository categoryRepository;
    private final RestaurantService restaurantService;

    public MenuItemService(MenuItemRepository menuItemRepository,
                           UserRepository userRepository,
                           RestaurantRepository restaurantRepository,
                           CategoryRepository categoryRepository,RestaurantService restaurantService) {
        this.menuItemRepository = menuItemRepository;
        this.userRepository = userRepository;
        this.restaurantRepository = restaurantRepository;
        this.categoryRepository = categoryRepository;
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
    // IMPLICIT TENANT METHODS (STAFF DASHBOARD)
    // ==========================================

    // Get full menu for the current staff member's restaurant
    public List<MenuItem> getMenuItemsForCurrentRestaurant() {
        Long restaurantId = getCurrentUserRestaurantId();
        return menuItemRepository.findByRestaurantId(restaurantId);
    }

    // Get menu items by category for current staff member's restaurant
    public List<MenuItem> getMenuItemsForCurrentRestaurantByCategory(Long categoryId) {
        if (categoryId == null || categoryId <= 0) {
            throw new InvalidInputException("Category ID must be a positive number");
        }

        Long restaurantId = getCurrentUserRestaurantId();
        return menuItemRepository.findByRestaurantIdAndCategoryId(restaurantId, categoryId);
    }

    // Get available menu items for public storefront / customer ordering
    public List<MenuItem> getAvailableMenuItemsForCurrentRestaurant() {
        Long restaurantId = getCurrentUserRestaurantId();
        return menuItemRepository.findByRestaurantIdAndAvailableTrue(restaurantId);
    }

    // Get available menu items by category for current restaurant
    public List<MenuItem> getAvailableMenuItemsForCurrentRestaurantByCategory(Long categoryId) {
        if (categoryId == null || categoryId <= 0) {
            throw new InvalidInputException("Category ID must be a positive number");
        }

        Long restaurantId = getCurrentUserRestaurantId();
        return menuItemRepository.findByRestaurantIdAndCategoryIdAndAvailableTrue(restaurantId, categoryId);
    }

    // ==========================================
    // EXPLICIT TENANT VALIDATION METHODS
    // ==========================================

    public List<MenuItem> getMenuItemsByRestaurant(Long restaurantId) {
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }

        validateTenantAccess(restaurantId);
        return menuItemRepository.findByRestaurantId(restaurantId);
    }

    public List<MenuItem> getMenuItemsByRestaurantAndCategory(Long restaurantId, Long categoryId) {
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }
        if (categoryId == null || categoryId <= 0) {
            throw new InvalidInputException("Category ID must be a positive number");
        }

        validateTenantAccess(restaurantId);
        return menuItemRepository.findByRestaurantIdAndCategoryId(restaurantId, categoryId);
    }

    public List<MenuItem> getAvailableMenuItemsByRestaurant(Long restaurantId) {
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }

        return menuItemRepository.findByRestaurantIdAndAvailableTrue(restaurantId);
    }

    public List<MenuItem> getAvailableMenuItemsByRestaurantAndCategory(Long restaurantId, Long categoryId) {
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }
        if (categoryId == null || categoryId <= 0) {
            throw new InvalidInputException("Category ID must be a positive number");
        }

        return menuItemRepository.findByRestaurantIdAndCategoryIdAndAvailableTrue(restaurantId, categoryId);
    }

    // Fetch single item by ID with dual-layer tenant boundary protection
    public MenuItem getMenuItemById(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidInputException("Menu Item ID must be a positive number");
        }

        Long currentTenantId = restaurantService.getCurrentUserRestaurantId();

        // LAYER 1: Database-level scope isolation
        MenuItem item = menuItemRepository.findByIdAndRestaurantId(id, currentTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu item not found with id: " + id));

        // LAYER 2: Application-level assertion check
        if (item.getRestaurant() == null || !item.getRestaurant().getId().equals(currentTenantId)) {
            throw new ResourceNotFoundException("Menu item not found with id: " + id);
        }

        return item;
    }

    // ==========================================
    // STAFF / ADMIN C.R.U.D. (TENANT PROTECTED)
    // ==========================================

    // Create Menu Item (Auto-binds to authenticated staff user's restaurant)
    public MenuItem createMenuItemForCurrentRestaurant(MenuItem menuItem) {
        if (menuItem == null || menuItem.getName() == null || menuItem.getName().trim().isEmpty()) {
            throw new InvalidInputException("Menu item name is required");
        }
        if (menuItem.getPrice() == null || menuItem.getPrice().doubleValue() < 0) {
            throw new InvalidInputException("Price must be a valid non-negative number");
        }

        Long restaurantId = getCurrentUserRestaurantId();

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found with id: " + restaurantId));

        // Validate provided category exists AND belongs to the same tenant
        if (menuItem.getCategory() != null && menuItem.getCategory().getId() != null) {
            Category category = categoryRepository.findById(menuItem.getCategory().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + menuItem.getCategory().getId()));

            if (!category.getRestaurant().getId().equals(restaurantId)) {
                throw new AccessDeniedException("Unauthorized: Category does not belong to your restaurant tenant.");
            }
            menuItem.setCategory(category);
        }

        menuItem.setRestaurant(restaurant);
        return menuItemRepository.save(menuItem);
    }

    // Update Menu Item (Dual-Layer Tenant Boundary Enforced)
    @Transactional
    public MenuItem updateMenuItem(Long menuItemId, MenuItem details) {
        if (menuItemId == null || menuItemId <= 0) {
            throw new InvalidInputException("Menu Item ID must be a positive number");
        }
        if (details == null || details.getName() == null || details.getName().trim().isEmpty()) {
            throw new InvalidInputException("Menu item name is required");
        }
        if (details.getPrice() == null || details.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidInputException("Price must be a valid non-negative number");
        }

        Long currentTenantId = restaurantService.getCurrentUserRestaurantId();

        // LAYER 1: Database-level scope isolation via findByIdAndRestaurantId
        MenuItem menuItem = menuItemRepository.findByIdAndRestaurantId(menuItemId, currentTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu Item not found with id: " + menuItemId));

        // LAYER 2: Application-level explicit assertion check
        if (!menuItem.getRestaurant().getId().equals(currentTenantId)) {
            throw new ResourceNotFoundException("Menu Item not found with id: " + menuItemId);
        }

        // Check category update with dual-layer tenant protection
        if (details.getCategory() != null && details.getCategory().getId() != null) {
            Category category = categoryRepository.findByIdAndRestaurantId(details.getCategory().getId(), currentTenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + details.getCategory().getId()));

            if (!category.getRestaurant().getId().equals(currentTenantId)) {
                throw new ResourceNotFoundException("Category not found with id: " + details.getCategory().getId());
            }
            menuItem.setCategory(category);
        }

        menuItem.setName(details.getName().trim());
        menuItem.setDescription(details.getDescription());
        menuItem.setPrice(details.getPrice());
        menuItem.setAvailable(details.getAvailable());

        return menuItemRepository.save(menuItem);
    }

    // Delete Menu Item (Dual-Layer Tenant Boundary Enforced)
    @Transactional
    public void deleteMenuItem(Long menuItemId) {
        if (menuItemId == null || menuItemId <= 0) {
            throw new InvalidInputException("Menu Item ID must be a positive number");
        }

        Long currentTenantId = restaurantService.getCurrentUserRestaurantId();

        // LAYER 1: Database-level scope isolation via findByIdAndRestaurantId
        MenuItem menuItem = menuItemRepository.findByIdAndRestaurantId(menuItemId, currentTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu Item not found with id: " + menuItemId));

        // LAYER 2: Application-level explicit assertion check
        if (!menuItem.getRestaurant().getId().equals(currentTenantId)) {
            throw new ResourceNotFoundException("Menu Item not found with id: " + menuItemId);
        }

        menuItemRepository.delete(menuItem);
    }

    @Transactional
    public MenuItem createMenuItemForRestaurant(Long restaurantId, Long categoryId, MenuItem menuItem) {
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }
        if (categoryId == null || categoryId <= 0) {
            throw new InvalidInputException("Category ID must be a positive number");
        }
        if (menuItem == null || menuItem.getName() == null || menuItem.getName().trim().isEmpty()) {
            throw new InvalidInputException("Menu item name is required");
        }
        if (menuItem.getPrice() == null || menuItem.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidInputException("Price must be a valid non-negative number");
        }

        // Enforce tenant ownership unless a Super Admin path/role is intentionally permitted
        validateTenantAccess(restaurantId);

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found: " + restaurantId));

        Category category = categoryRepository.findByIdAndRestaurantId(categoryId, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category " + categoryId + " does not belong to restaurant " + restaurantId));

        menuItem.setName(menuItem.getName().trim());
        menuItem.setRestaurant(restaurant);
        menuItem.setCategory(category);
        return menuItemRepository.save(menuItem);
    }

    @Transactional
    public MenuItem updateMenuItemForRestaurant(Long menuItemId, Long restaurantId, MenuItem details) {
        if (menuItemId == null || menuItemId <= 0) {
            throw new InvalidInputException("Menu Item ID must be a positive number");
        }
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }
        if (details == null || details.getName() == null || details.getName().trim().isEmpty()) {
            throw new InvalidInputException("Menu item name is required");
        }
        if (details.getPrice() == null || details.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidInputException("Price must be a valid non-negative number");
        }

        validateTenantAccess(restaurantId);

        MenuItem existingItem = menuItemRepository.findById(menuItemId)
                .orElseThrow(() -> new ResourceNotFoundException("MenuItem not found: " + menuItemId));

        if (existingItem.getRestaurant() == null || !existingItem.getRestaurant().getId().equals(restaurantId)) {
            throw new AccessDeniedException(
                    "Unauthorized: Menu item " + menuItemId + " does not belong to restaurant " + restaurantId);
        }

        if (details.getCategory() != null && details.getCategory().getId() != null) {
            Category category = categoryRepository.findByIdAndRestaurantId(details.getCategory().getId(), restaurantId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Category " + details.getCategory().getId() + " not found for restaurant " + restaurantId));
            existingItem.setCategory(category);
        }

        existingItem.setName(details.getName().trim());
        existingItem.setDescription(details.getDescription());
        existingItem.setPrice(details.getPrice());
        existingItem.setAvailable(details.getAvailable());

        return menuItemRepository.save(existingItem);
    }

    @Transactional
    public void deleteMenuItemForRestaurant(Long menuItemId, Long restaurantId) {
        if (menuItemId == null || menuItemId <= 0) {
            throw new InvalidInputException("Menu Item ID must be a positive number");
        }
        if (restaurantId == null || restaurantId <= 0) {
            throw new InvalidInputException("Restaurant ID must be a positive number");
        }

        validateTenantAccess(restaurantId);

        MenuItem existingItem = menuItemRepository.findById(menuItemId)
                .orElseThrow(() -> new ResourceNotFoundException("MenuItem not found: " + menuItemId));

        if (existingItem.getRestaurant() == null || !existingItem.getRestaurant().getId().equals(restaurantId)) {
            throw new AccessDeniedException(
                    "Unauthorized: Menu item " + menuItemId + " does not belong to restaurant " + restaurantId);
        }

        menuItemRepository.delete(existingItem);
    }
}