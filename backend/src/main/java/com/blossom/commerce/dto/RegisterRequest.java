package com.blossom.commerce.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @Schema(example = "Ana Smith")
        @NotBlank(message = "name is required")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @Schema(example = "ana@example.com")
        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid email address")
        @Size(max = 160, message = "email must be at most 160 characters")
        String email,

        @Schema(example = "s3cure-passw0rd")
        @NotBlank(message = "password is required")
        @Size(min = 8, max = 72, message = "password must be between 8 and 72 characters")
        String password) {
}
