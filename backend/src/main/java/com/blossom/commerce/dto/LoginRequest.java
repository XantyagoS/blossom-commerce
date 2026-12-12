package com.blossom.commerce.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(example = "ana@example.com")
        @NotBlank(message = "email is required")
        String email,

        @Schema(example = "s3cure-passw0rd")
        @NotBlank(message = "password is required")
        String password) {
}
