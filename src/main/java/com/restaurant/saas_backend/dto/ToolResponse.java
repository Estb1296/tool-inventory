package com.restaurant.saas_backend.dto;

import com.restaurant.saas_backend.model.Tool;

import java.time.Instant;
import java.util.UUID;

public record ToolResponse(Long id, String assetTag, UUID qrToken, String name, String category,
                           String serialNumber, String epicorPartNum, String homeLocationCode,
                           String currentLocationCode, Tool.Status status,
                           String holderEmployeeNumber, Instant dueAt) {
    public static ToolResponse from(Tool t) {
        return new ToolResponse(t.getId(), t.getAssetTag(), t.getQrToken(), t.getName(),
                t.getCategory(), t.getSerialNumber(), t.getEpicorPartNum(),
                t.getHomeLocation().getCode(),
                t.getCurrentLocation() != null ? t.getCurrentLocation().getCode() : null,
                t.getStatus(),
                t.getCurrentHolder() != null ? t.getCurrentHolder().getEmployeeNumber() : null,
                t.getDueAt());
    }
}
