package com.blossom.commerce.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CheckoutRequest(
        @NotNull(message = "cartId is required")
        UUID cartId,

        @NotBlank(message = "customerName is required")
        @Size(max = 120, message = "name must be at most 120 characters")
        String customerName,

        @NotBlank(message = "customerEmail is required")
        @Email(message = "customerEmail must be a valid email address")
        @Size(max = 160, message = "customerEmail must be at most 160 characters")
        String customerEmail,

        @NotBlank(message = "shippingAddress is required")
        @Size(max = 300, message = "shippingAddress must be at most 300 characters")
        String shippingAddress) {
}
