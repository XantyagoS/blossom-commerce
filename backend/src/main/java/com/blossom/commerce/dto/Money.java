package com.blossom.commerce.dto;

import com.blossom.commerce.config.CurrencyProperties;

/**
 * Monetary amount expressed as an integer number of minor units.
 * Example: {@code {"amount": 129900, "currency": "USD", "decimals": 2}} is USD 1,299.00.
 */
public record Money(long amount, String currency, int decimals) {

    public static Money of(long amount, CurrencyProperties currency) {
        return new Money(amount, currency.code(), currency.decimals());
    }
}
