package com.restaurant.saas_backend.dto;

import com.restaurant.saas_backend.model.StorageLocation;

import java.util.UUID;

public record LocationResponse(Long id, String code, UUID qrToken, String zone,
                               String description, boolean active) {
    public static LocationResponse from(StorageLocation l) {
        return new LocationResponse(l.getId(), l.getCode(), l.getQrToken(),
                l.getZone(), l.getDescription(), l.isActive());
    }
}
