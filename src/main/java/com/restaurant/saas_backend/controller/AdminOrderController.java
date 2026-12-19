package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.model.OrderStatus;
import com.restaurant.saas_backend.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/orders")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * System-wide lookup across all tenants.
     */
    @GetMapping
    public ResponseEntity<List<Order>> getAllOrdersInSystem() {
        return ResponseEntity.ok(orderService.getAllOrders());
    }

    /**
     * Inspect orders for a specific tenant without requiring tenant context authorization.
     */
    @GetMapping("/tenants/{tenantId}")
    public ResponseEntity<List<Order>> getOrdersForTenantByAdmin(@PathVariable Long tenantId) {
        return ResponseEntity.ok(orderService.getOrdersForTenantForAdmin(tenantId));
    }

    /**
     * System override to update an order's status (e.g., clearing stuck orders or handling refunds).
     */
    @PatchMapping("/{orderId}/force-status")
    public ResponseEntity<Order> forceUpdateOrderStatus(
            @PathVariable Long orderId,
            @RequestParam OrderStatus status) {
        return ResponseEntity.ok(orderService.forceUpdateOrderStatusForAdmin(orderId, status));
    }

    /**
     * Hard administrative purge of an order record across any tenant.
     */
    @DeleteMapping("/{orderId}/force-delete")
    public ResponseEntity<Void> forceDeleteOrder(@PathVariable Long orderId) {
        orderService.forceDeleteOrderForAdmin(orderId);
        return ResponseEntity.noContent().build();
    }
}