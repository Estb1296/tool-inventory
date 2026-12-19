package com.restaurant.saas_backend.dto;

import com.restaurant.saas_backend.model.OrderType;
import com.restaurant.saas_backend.model.PaymentMethod;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Setter
@Getter
public class PosOrderRequest {

    // Getters and Setters
    private OrderType orderType;        // WALK_IN, DINE_IN, TAKEOUT
    private PaymentMethod paymentMethod; // CASH, CARD_TERMINAL
    private String tableNumber;         // Optional
    private List<OrderItemRequest> items;
    private String customerName;// Required for guest checkout


    @Setter
    @Getter
    public static class OrderItemRequest {
        private Long menuItemId;
        private Integer quantity;
        private String notes; // Special instructions (e.g., "no onions")
        private String heatLevel;   // "no-heat", "medium", "hot", or null
        private String drinkSize;   // "medium", "large", or null

    }

}