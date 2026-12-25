package com.restaurant.saas_backend.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

public record LocationRequest(
        @NotBlank(message = "code is required") @Size(max = 64) String code,
        @Size(max = 64) String zone,
        @Size(max = 255) String description) {}