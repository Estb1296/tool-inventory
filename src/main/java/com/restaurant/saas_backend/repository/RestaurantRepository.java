package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.Restaurant;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;


import java.util.List;
import java.util.Optional;

@Repository
public interface RestaurantRepository extends JpaRepository<Restaurant, Long> {

    // Lookup restaurant by unique contact/account email
    Optional<Restaurant> findByEmail(String email);

    // Get all restaurants belonging to a specific account owner
    List<Restaurant> findByOwnerId(Long ownerId);

    // Filter tenants by subscription status (ACTIVE, TRIAL, CANCELLED)
    List<Restaurant> findBySubscriptionStatus(String subscriptionStatus);

    // Check if an account email is already registered (useful during onboarding)
    boolean existsByEmail(String email);

    boolean existsBySlug(String sanitizedSlug);

    // Fixed: return Optional<Restaurant> instead of ScopedValue
    @EntityGraph(attributePaths = {"menuItems"})
    Optional<Restaurant> findBySlug(String slug);

    @Query("SELECT DISTINCT r FROM Restaurant r " +
            "LEFT JOIN FETCH r.menuItems mi " +
            "LEFT JOIN FETCH mi.category c " +
            "WHERE r.slug = :slug")
    Optional<Restaurant> findBySlugWithMenu(@Param("slug") String slug);

}