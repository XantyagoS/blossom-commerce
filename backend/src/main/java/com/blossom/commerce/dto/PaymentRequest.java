package com.blossom.commerce.dto;

import com.blossom.commerce.model.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Simulated payment: no gateway is called and no card data is collected.
 *
 * @param amount amount in minor units; must match the order total exactly
 */
public record PaymentRequest(
        @Schema(example = "CREDIT_CARD")
        @NotNull(message = "method is required")
        PaymentMethod method,

        @Schema(description = "Amount in minor units; must equal the order total", example = "259800")
        @NotNull(message = "amount is required")
        @Positive(message = "amount must be greater than 0")
        Long amount) {
}
