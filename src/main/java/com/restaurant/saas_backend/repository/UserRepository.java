package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User,Long> {

    // Find user by email for login (CRITICAL!)
    Optional<User> findByRestaurantIdAndEmail(Long restaurantId, String email);

    // Get all users for a restaurant
    List<User> findByRestaurantId(Long restaurantId);

    // Check if user exists
    boolean existsByRestaurantIdAndEmail(Long restaurantId, String email);

    // Find by email only (useful for some queries)
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String sanitizedEmail);
}
