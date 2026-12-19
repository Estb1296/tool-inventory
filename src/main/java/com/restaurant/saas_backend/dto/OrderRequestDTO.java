package com.restaurant.saas_backend.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Setter
@Getter
public class OrderRequestDTO {

    // --- MAIN DTO GETTERS AND SETTERS ---
    private Long restaurantId;
    private Double totalAmount;
    private List<OrderItemDTO> orderItems;
    private Long orderId;

    // --- NESTED ITEM DTO ---
    @Setter
    @Getter
    public static class OrderItemDTO {
        // Getters and Setters
        private Long menuItemId;
        private String name;
        private Integer quantity;
        private Double unitPrice;
        private String specialInstructions;
        private String heatLevel;

    }

}
