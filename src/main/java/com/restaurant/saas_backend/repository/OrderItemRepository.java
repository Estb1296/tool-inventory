package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    Optional<OrderItem> findByIdAndOrder_Restaurant_Id(Long id, Long tenantId);

    // Get all line items associated with a specific order ID
    List<OrderItem> findByOrderId(Long orderId);

    // Get all order items for a specific menu item scoped to the current tenant/restaurant
    List<OrderItem> findByMenuItemIdAndOrderRestaurantId(Long menuItemId, Long restaurantId);


    List<OrderItem> findByMenuItemId(Long id);

}