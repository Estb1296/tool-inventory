package com.restaurant.saas_backend.controller;


import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.service.OrderService;
import com.restaurant.saas_backend.service.SquarePaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/customer/payments")
@RequiredArgsConstructor
public class SquarePaymentController {

    private final SquarePaymentService squarePaymentService;
    private final OrderService orderService;

    @PostMapping("/square-checkout")
    public ResponseEntity<Map<String, Object>> processSquarePayment(
            @RequestParam Long orderId,
            @RequestParam String sourceId,
            @RequestParam String locationId,
            @RequestHeader(value = "X-Order-Token", required = false) String orderToken) throws Exception {

        Order order = orderService.getOrderForPayment(orderId, orderToken);
        Optional<String> paymentId = squarePaymentService.processPayment(order, sourceId, locationId);

        if (paymentId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", "Square payment processing failed."));
        }

        orderService.markOrderPaid(orderId);

        Map<String, Object> responseData = new HashMap<>();
        responseData.put("success", true);
        responseData.put("paymentId", paymentId.get());
        return ResponseEntity.ok(responseData);
    }
}