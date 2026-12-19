package com.restaurant.saas_backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateTenantRequest {

    @NotBlank(message = "Business name is required")
    private String name;

    @NotBlank(message = "URL slug is required")
    private String slug;

    @NotBlank(message = "Owner email is required")
    @Email(message = "Invalid email format")
    private String ownerEmail;

    @NotBlank(message = "Owner full name is required")
    private String ownerFullName;

    private String initialThemeId = "modern_minimal";
}
