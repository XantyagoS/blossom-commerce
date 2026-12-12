package com.blossom.commerce.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Payload used to create or replace a product.
 *
 * @param price price as an integer number of minor units of the store currency
 *              (e.g. 129900 = USD 1,299.00 when the currency has 2 decimals)
 */
public record ProductRequest(
        @NotBlank(message = "name is required")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @Size(max = 1000, message = "description must be at most 1000 characters")
        String description,

        @NotNull(message = "price is required")
        @Positive(message = "price must be greater than 0")
        @Max(value = MAX_PRICE, message = "price must be at most " + MAX_PRICE + " minor units")
        Long price,

        @NotNull(message = "stock is required")
        @Min(value = 0, message = "stock must not be negative")
        Integer stock,

        @Size(max = 60, message = "category must be at most 60 characters")
        String category,

        @Size(max = 500, message = "imageUrl must be at most 500 characters")
        String imageUrl) {

    /** Upper bound that keeps order totals (max 999 units per line) far from overflowing a long. */
    public static final long MAX_PRICE = 1_000_000_000_000L;
}
