package com.restaurant.saas_backend.dto; // or .payload / .request to match your existing auth DTOs

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

public record MfaVerifyRequest(
        @Getter
        @Setter
        @NotBlank(message = "challengeId is required")
        @Size(max = 64, message = "challengeId is too long")
        String challengeId,

        @Getter
        @Setter
        @NotBlank(message = "code is required")
        @Pattern(regexp = "^\\d{6}$", message = "code must be a 6-digit number")
        String code
) {}