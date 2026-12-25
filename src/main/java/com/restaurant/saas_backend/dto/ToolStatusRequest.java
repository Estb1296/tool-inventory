package com.restaurant.saas_backend.dto;

import com.restaurant.saas_backend.model.Tool;
import jakarta.validation.constraints.NotNull;

public record ToolStatusRequest(@NotNull(message = "status is required") Tool.Status status) {}
