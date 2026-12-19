package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    // Fetch all categories for a restaurant
    List<Category> findByRestaurantId(Long restaurantId);

    // Fetch categories ordered by their menu display order (CRITICAL for storefront/menu display)
    List<Category> findByRestaurantIdOrderByDisplayOrderAsc(Long restaurantId);

    // Fetch category by ID scoped to tenant
    Optional<Category> findByIdAndRestaurantId(Long id, Long restaurantId);

    // Fast check for category existence within a restaurant tenant
    boolean existsByNameAndRestaurantId(String name, Long restaurantId);
}