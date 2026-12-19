package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.MenuItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {

    // Get menu for a restaurant (CRITICAL for dashboard)
    List<MenuItem> findByRestaurantId(Long restaurantId);

    // Get menu items for a category
    List<MenuItem> findByRestaurantIdAndCategoryId(Long restaurantId, Long categoryId);

    // Get available items only
    List<MenuItem> findByRestaurantIdAndAvailableTrue(Long restaurantId);

    // Get available items in a category
    List<MenuItem> findByRestaurantIdAndCategoryIdAndAvailableTrue(Long restaurantId, Long categoryId);

    // Scopes lookup to both Menu Item ID AND Tenant Restaurant ID
    Optional<MenuItem> findByIdAndRestaurantId(Long id, Long restaurantId);

}