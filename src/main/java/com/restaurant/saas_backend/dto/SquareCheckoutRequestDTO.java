package com.restaurant.saas_backend.dto;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class SquareCheckoutRequestDTO {
    private OrderRequestDTO orderDto;
    private String token;        // The single-use card token / nonce from Square Web SDK
    private String locationId;   // Your Square business location ID

}