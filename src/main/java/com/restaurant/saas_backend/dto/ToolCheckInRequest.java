package com.restaurant.saas_backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ToolCheckInRequest(
        UUID eventId,
        @NotNull(message = "toolQrToken is required") UUID toolQrToken,
        @NotNull(message = "locationQrToken is required") UUID locationQrToken,
        boolean allowWrongShelf,
        @Size(max = 500, message = "notes must be 500 characters or fewer") String notes
) {
}