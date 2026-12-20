package com.restaurant.saas_backend.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

public record MfaResendRequest(
        @Getter
        @Setter
        @NotBlank(message = "challengeId is required")
        @Size(max = 64, message = "challengeId is too long")
        String challengeId
) {}