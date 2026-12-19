package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.model.OrderItem;
import com.restaurant.saas_backend.service.OrderItemService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/staff")
@PreAuthorize("hasAnyRole('STAFF', 'RESTAURANT_ADMIN', 'SUPER_ADMIN')")
public class StaffOrderItemController {

    private final OrderItemService orderItemService;

    public StaffOrderItemController(OrderItemService orderItemService) {
        this.orderItemService = orderItemService;
    }

    @GetMapping("/orders/{orderId}/items")
    public ResponseEntity<List<OrderItem>> getOrderItemsByOrderId(@PathVariable Long orderId) {
        return ResponseEntity.ok(orderItemService.getOrderItemsByOrderIdForStaff(orderId));
    }

    @GetMapping("/order-items/{id}")
    public ResponseEntity<OrderItem> getOrderItemById(@PathVariable Long id) {
        return ResponseEntity.ok(orderItemService.getOrderItemByIdForStaff(id));
    }

    @GetMapping("/menu-items/{menuItemId}/order-items")
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<OrderItem>> getOrderItemsByMenuItemId(@PathVariable Long menuItemId) {
        return ResponseEntity.ok(orderItemService.getOrderItemsByMenuItemIdForStaff(menuItemId));
    }

    @PostMapping("/orders/{orderId}/items")
    public ResponseEntity<OrderItem> addOrderItem(
            @PathVariable Long orderId,
            @RequestParam Long menuItemId,
            @RequestParam Integer quantity,
            @RequestParam(required = false) String specialInstructions) {
        OrderItem item = orderItemService.addOrderItemForStaff(orderId, menuItemId, quantity, specialInstructions);
        return ResponseEntity.status(HttpStatus.CREATED).body(item);
    }

    @PutMapping("/order-items/{id}")
    public ResponseEntity<OrderItem> updateOrderItem(
            @PathVariable Long id,
            @RequestParam Integer quantity,
            @RequestParam(required = false) String specialInstructions) {
        return ResponseEntity.ok(orderItemService.updateOrderItemForStaff(id, quantity, specialInstructions));
    }

    @DeleteMapping("/order-items/{id}")
    public ResponseEntity<Void> deleteOrderItem(@PathVariable Long id) {
        orderItemService.deleteOrderItemForStaff(id);
        return ResponseEntity.noContent().build();
    }
}
