package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.dto.PosOrderRequest;
import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.model.OrderStatus;
import com.restaurant.saas_backend.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/staff/orders")
@PreAuthorize("hasAnyRole('STAFF', 'RESTAURANT_ADMIN', 'SUPER_ADMIN')")
public class StaffOrderController {

    private final OrderService orderService;

    public StaffOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // ==========================================
    // IMPLICIT TENANT ROUTES (Standard Queue Views)
    // ==========================================

    @GetMapping
    public ResponseEntity<List<Order>> getLiveKitchenQueue() {
        return ResponseEntity.ok(orderService.getOrdersForCurrentRestaurant());
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<Order>> getOrdersByStatus(@PathVariable OrderStatus status) {
        return ResponseEntity.ok(orderService.getOrdersForCurrentRestaurantByStatus(status));
    }

    // ==========================================
    // EXPLICIT TENANT ROUTES (Reports & Auditing)
    // ==========================================

    @GetMapping("/restaurant/{restaurantId}")
    public ResponseEntity<List<Order>> getOrdersByRestaurant(@PathVariable Long restaurantId) {
        return ResponseEntity.ok(orderService.getOrdersByRestaurant(restaurantId));
    }

    @GetMapping("/restaurant/{restaurantId}/chronological")
    public ResponseEntity<List<Order>> getOrdersByCreation(@PathVariable Long restaurantId) {
        return ResponseEntity.ok(orderService.getOrdersByCreationAtRestaurant(restaurantId));
    }

    @GetMapping("/restaurant/{restaurantId}/user/{userId}")
    public ResponseEntity<List<Order>> getOrdersByRestaurantAndUser(
            @PathVariable Long restaurantId,
            @PathVariable Long userId) {
        return ResponseEntity.ok(orderService.getOrderByRestaurantIdAndUserId(userId, restaurantId));
    }

    @GetMapping("/restaurant/{restaurantId}/status/{status}")
    public ResponseEntity<List<Order>> getOrdersByRestaurantAndStatus(
            @PathVariable Long restaurantId,
            @PathVariable OrderStatus status) {
        return ResponseEntity.ok(orderService.getOrderByRestaurantIdAndStatus(restaurantId, status));
    }

    // ==========================================
    // STAFF WRITE / UPDATE / DELETE OPERATIONS
    // ==========================================

    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getStaffOrderById(@PathVariable Long orderId) {
        return ResponseEntity.ok(orderService.getStaffOrderById(orderId));
    }

    @PatchMapping("/{orderId}/status")
    public ResponseEntity<Order> updateOrderStatus(
            @PathVariable Long orderId,
            @RequestParam OrderStatus status) {
        return ResponseEntity.ok(orderService.updateOrderStatusForCurrentRestaurant(orderId, status));
    }

    @DeleteMapping("/{orderId}")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> deleteOrder(@PathVariable Long orderId) {
        orderService.deleteOrderForCurrentRestaurant(orderId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/checkout")
    public ResponseEntity<Order> processPosCheckout(@RequestBody PosOrderRequest request) {
        Order createdOrder = orderService.createPosOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdOrder);
    }
}