package com.blossom.commerce.dto;

import com.blossom.commerce.model.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Simulated payment: no gateway is called and no card data is collected.
 *
 * @param amount amount in minor units; must match the order total exactly
 */
public record PaymentRequest(
        @NotNull(message = "method is required")
        PaymentMethod method,

        @NotNull(message = "amount is required")
        @Positive(message = "amount must be greater than 0")
        Long amount) {
}
