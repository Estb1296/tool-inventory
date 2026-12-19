package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.dto.PosOrderRequest;
import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.service.OrderService;
import com.stripe.exception.StripeException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/customer/orders")
public class CustomerOrderController {

    private final OrderService orderService;

    public CustomerOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * Places a new order for the currently authenticated customer at a specific restaurant tenant.
     * Expects: POST /api/v1/customer/orders?restaurantId=123
     */
    @PostMapping
    public ResponseEntity<Order> createOrder(
            @RequestParam Long restaurantId,
            @RequestBody Order orderRequest) {
        Order createdOrder = orderService.createOrderForCurrentUser(restaurantId, orderRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdOrder);
    }

    /**
     * Retrieves all order history for the logged-in customer.
     */
    @GetMapping
    public ResponseEntity<List<Order>> getMyOrders() {
        return ResponseEntity.ok(orderService.getOrdersForCurrentUser());
    }

    /**
     * Retrieves the most recent order for the logged-in customer.
     */
    @GetMapping("/latest")
    public ResponseEntity<Order> getMyLatestOrder() {
        return ResponseEntity.ok(orderService.getLatestOrderForCurrentUser());
    }

    /**
     * Retrieves a specific order by ID (enforces user ownership security).
     */
    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getOrderById(@PathVariable Long orderId) {
        return ResponseEntity.ok(orderService.getCustomerOrderById(orderId));
    }

    /**
     * Cancels an order owned by the customer (only if orderStatus is PENDING).
     */
    @DeleteMapping("/{orderId}/cancel")
    public ResponseEntity<Void> cancelMyOrder(@PathVariable Long orderId) {
        orderService.cancelCustomerOrder(orderId);
        return ResponseEntity.noContent().build();
    }
    /**
     * Endpoint hit by the React storefront to place an online pickup order
     * and initialize a Stripe payment intent.
     * POST /api/v1/customer/orders/online-checkout?restaurantId=1
     */
    @PostMapping("/online-checkout")
    public ResponseEntity<Map<String, Object>> createOnlineCheckout(
            @RequestParam Long restaurantId,
            @RequestBody PosOrderRequest request) {
        try {
            // Calls your service method!
            Map<String, Object> response = orderService.createOnlineOrderWithPayment(restaurantId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }
}