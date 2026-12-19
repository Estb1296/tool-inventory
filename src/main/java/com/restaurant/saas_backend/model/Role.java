package com.restaurant.saas_backend.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum Role {
    SUPER_ADMIN("SUPER_ADMIN"),
    RESTAURANT_ADMIN("RESTAURANT_ADMIN"),
    STAFF("STAFF"),
    ROLE_SUPER_ADMIN("ROLE_SUPER_ADMIN"),
    ROLE_RESTAURANT_ADMIN("ROLE_RESTAURANT_ADMIN"),
    ROLE_STAFF("ROLE_STAFF"),
    ROLE_CUSTOMER("ROLE_CUSTOMER");

    private final String value;

    Role(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static Role fromValue(String text) {
        if (text == null) {
            return null;
        }
        for (Role r : Role.values()) {
            if (r.name().equalsIgnoreCase(text) || r.value.equalsIgnoreCase(text)) {
                return r;
            }
        }
        // Fallback normalization if unrecognized format is passed
        String normalized = text.startsWith("ROLE_") ? text.substring(5) : text;
        return Role.valueOf(normalized.toUpperCase());
    }
}