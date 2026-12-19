package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    // Database-level tenant isolation
    Optional<Order> findByIdAndRestaurantId(Long id, Long restaurantId);

    List<Order> findByRestaurantId(Long restaurantId);

    List<Order> findByRestaurantIdAndOrderStatus(Long restaurantId, OrderStatus status);

    List<Order> findByRestaurantIdAndUserId(Long restaurantId, Long userId);

    List<Order> findByRestaurantIdOrderByCreatedAtDesc(Long restaurantId);

    // Customer scoping
    List<Order> findByUserId(Long userId);

    Optional<Order> findFirstByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Order> findByIdAndUserId(Long id, Long userId);
}