package com.blossom.commerce.model;

/**
 * Currency of the store, fixed in code.
 *
 * <p>Every amount (prices, line totals, order totals, payments) is a {@code long} number of
 * minor units: with {@link #DECIMALS} = 2, the value {@code 129900} means USD 1,299.00.
 * Clients convert for display with {@code amount / 10^DECIMALS}.
 */
public final class StoreCurrency {

    /** ISO 4217 currency code. */
    public static final String CODE = "USD";

    /** Number of decimal digits represented by the minor units (cents). */
    public static final int DECIMALS = 2;

    private StoreCurrency() {
    }
}
