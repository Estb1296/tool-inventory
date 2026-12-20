package com.restaurant.saas_backend.dto;

import com.restaurant.saas_backend.model.Tool;

import java.time.Instant;
import java.util.UUID;

public record ToolScanResponse(
        UUID eventId,
        String assetTag,
        String toolName,
        Tool.Status status,
        String holderEmployeeNumber,
        String expectedLocationCode,
        String scannedLocationCode,
        boolean wrongShelf,
        Instant dueAt
) {
}