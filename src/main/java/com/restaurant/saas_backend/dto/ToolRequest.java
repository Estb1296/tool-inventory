package com.restaurant.saas_backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

public record ToolRequest(
        @NotBlank(message = "assetTag is required") @Size(max = 64) String assetTag,
        @NotBlank(message = "name is required") @Size(max = 120) String name,
        @Size(max = 64) String category,
        @Size(max = 120) String serialNumber,
        @Size(max = 64) String epicorPartNum,
        @NotNull(message = "homeLocationId is required") Long homeLocationId) {}
