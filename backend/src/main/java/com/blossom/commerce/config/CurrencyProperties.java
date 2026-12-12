package com.blossom.commerce.config;

import java.util.Currency;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Store currency. Every amount is persisted as a whole number of minor units
 * (e.g. cents); {@code decimals} tells clients how to convert it back
 * ({@code amount / 10^decimals}).
 *
 * @param code     ISO 4217 currency code, e.g. USD
 * @param decimals number of minor-unit digits; defaults to the ISO default for the currency
 */
@ConfigurationProperties(prefix = "app.currency")
public record CurrencyProperties(String code, Integer decimals) {

    public static final int MAX_DECIMALS = 4;

    public CurrencyProperties {
        code = (code == null || code.isBlank()) ? "USD" : code.trim().toUpperCase(Locale.ROOT);
        Currency currency = Currency.getInstance(code);
        if (decimals == null) {
            decimals = Math.max(currency.getDefaultFractionDigits(), 0);
        }
        if (decimals < 0 || decimals > MAX_DECIMALS) {
            throw new IllegalArgumentException("app.currency.decimals must be between 0 and " + MAX_DECIMALS);
        }
    }

    public static CurrencyProperties of(String code) {
        return new CurrencyProperties(code, null);
    }
}
