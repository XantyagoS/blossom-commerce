package com.blossom.commerce.dto;

import com.blossom.commerce.model.StoreCurrency;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Monetary amount expressed as an integer number of minor units.
 * Example: {@code {"amount": 129900, "currency": "USD", "decimals": 2}} is USD 1,299.00.
 */
@Schema(description = "Amount in minor units; display value = amount / 10^decimals")
public record Money(
        @Schema(description = "Integer amount in minor units", example = "129900") long amount,
        @Schema(description = "ISO 4217 currency code", example = "USD") String currency,
        @Schema(description = "Number of minor-unit digits", example = "2") int decimals) {

    /** Amount in minor units of the store currency ({@link StoreCurrency}). */
    public static Money of(long amount) {
        return new Money(amount, StoreCurrency.CODE, StoreCurrency.DECIMALS);
    }
}
