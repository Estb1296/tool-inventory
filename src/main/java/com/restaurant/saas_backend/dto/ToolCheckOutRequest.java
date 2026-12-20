package com.restaurant.saas_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record ToolCheckOutRequest(
        UUID eventId,
        @NotNull(message = "toolQrToken is required") UUID toolQrToken,
        @NotBlank(message = "jobNumber is required")
        @Size(max = 64, message = "jobNumber must be 64 characters or fewer") String jobNumber,
        Instant dueAt,
        @Size(max = 500, message = "notes must be 500 characters or fewer") String notes
) {
}