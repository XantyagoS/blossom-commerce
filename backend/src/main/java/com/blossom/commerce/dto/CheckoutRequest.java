package com.blossom.commerce.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Checkout of the authenticated user's cart. Customer name and email come from the account.
 */
public record CheckoutRequest(
        @Schema(example = "1 Main St, Springfield")
        @NotBlank(message = "shippingAddress is required")
        @Size(max = 300, message = "shippingAddress must be at most 300 characters")
        String shippingAddress) {
}
