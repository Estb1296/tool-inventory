package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.model.OrderItem;
import com.restaurant.saas_backend.service.OrderItemService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminOrderItemController {

    private final OrderItemService orderItemService;

    public AdminOrderItemController(OrderItemService orderItemService) {
        this.orderItemService = orderItemService;
    }

    /**
     * Cross-tenant lookup for maintenance/debugging.
     */
    @GetMapping("/tenants/{tenantId}/orders/{orderId}/items")
    public ResponseEntity<List<OrderItem>> adminGetOrderItems(
            @PathVariable Long tenantId,
            @PathVariable Long orderId) {
        return ResponseEntity.ok(orderItemService.getOrderItemsByOrderIdForAdmin(orderId, tenantId));
    }

    /**
     * Force-update an order item's quantity or notes, bypassing standard status restrictions.
     */
    @PutMapping("/order-items/{id}/force-update")
    public ResponseEntity<OrderItem> adminForceUpdateOrderItem(
            @PathVariable Long id,
            @RequestParam Integer quantity,
            @RequestParam(required = false) String specialInstructions) {
        return ResponseEntity.ok(orderItemService.forceUpdateOrderItemForAdmin(id, quantity, specialInstructions));
    }

    /**
     * Hard system purge of a stuck line item.
     */
    @DeleteMapping("/order-items/{id}/force-delete")
    public ResponseEntity<Void> adminForceDeleteOrderItem(@PathVariable Long id) {
        orderItemService.forceDeleteOrderItemForAdmin(id);
        return ResponseEntity.noContent().build();
    }
}