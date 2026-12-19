package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.model.OrderItem;
import com.restaurant.saas_backend.service.OrderItemService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/public/tenants/{tenantId}")
public class CustomerOrderItemController {

    private final OrderItemService orderItemService;

    public CustomerOrderItemController(OrderItemService orderItemService) {
        this.orderItemService = orderItemService;
    }

    @GetMapping("/orders/{orderId}/items")
    public ResponseEntity<List<OrderItem>> getOrderItemsByOrderId(
            @PathVariable Long tenantId,
            @PathVariable Long orderId,
            @RequestHeader(value = "X-Order-Token", required = false) String orderToken) {
        return ResponseEntity.ok(orderItemService.getOrderItemsByOrderIdForCustomer(orderId, tenantId, orderToken));
    }

    @GetMapping("/order-items/{id}")
    public ResponseEntity<OrderItem> getOrderItemById(
            @PathVariable Long tenantId,
            @PathVariable Long id,
            @RequestHeader(value = "X-Order-Token", required = false) String orderToken) {
        return ResponseEntity.ok(orderItemService.getOrderItemByIdForCustomer(id, tenantId, orderToken));
    }

    @PostMapping("/orders/{orderId}/items")
    public ResponseEntity<OrderItem> addOrderItem(
            @PathVariable Long tenantId,
            @PathVariable Long orderId,
            @RequestParam Long menuItemId,
            @RequestParam Integer quantity,
            @RequestParam(required = false) String specialInstructions,
            @RequestHeader(value = "X-Order-Token", required = false) String orderToken) {
        OrderItem item = orderItemService.addOrderItemForCustomer(orderId, menuItemId, quantity, specialInstructions, tenantId, orderToken);
        return ResponseEntity.status(HttpStatus.CREATED).body(item);
    }

    @PutMapping("/order-items/{id}")
    public ResponseEntity<OrderItem> updateOrderItem(
            @PathVariable Long tenantId,
            @PathVariable Long id,
            @RequestParam Integer quantity,
            @RequestParam(required = false) String specialInstructions,
            @RequestHeader(value = "X-Order-Token", required = false) String orderToken) {
        return ResponseEntity.ok(orderItemService.updateOrderItemForCustomer(id, quantity, specialInstructions, tenantId, orderToken));
    }

    @DeleteMapping("/order-items/{id}")
    public ResponseEntity<Void> deleteOrderItem(
            @PathVariable Long tenantId,
            @PathVariable Long id,
            @RequestHeader(value = "X-Order-Token", required = false) String orderToken) {
        orderItemService.deleteOrderItemForCustomer(id, tenantId, orderToken);
        return ResponseEntity.noContent().build();
    }
}