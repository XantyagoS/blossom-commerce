package com.blossom.commerce.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Places an order for the authenticated user. Customer name and email come from the account.
 * Without {@code items} the order is created from the user's cart; with {@code items} it is created
 * from those products and the cart is left untouched.
 */
public record CheckoutRequest(
        @Schema(example = "1 Main St, Springfield")
        @NotBlank(message = "shippingAddress is required")
        @Size(max = 300, message = "shippingAddress must be at most 300 characters")
        String shippingAddress,

        @Schema(description = "Optional. Products to order directly; omit to order the cart. "
                + "Repeated productIds are merged.")
        @Size(min = 1, max = 50, message = "items must contain between 1 and 50 lines")
        List<@Valid @NotNull(message = "items must not contain null lines") OrderItemRequest> items) {

    /** Checkout of the cart. */
    public CheckoutRequest(String shippingAddress) {
        this(shippingAddress, null);
    }

    public boolean fromCart() {
        return items == null;
    }
}
