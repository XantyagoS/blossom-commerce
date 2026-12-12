package com.blossom.commerce.model;

/**
 * Order lifecycle: an order is {@link #CREATED} at checkout and becomes {@link #PAID}
 * once its payment is registered.
 */
public enum OrderStatus {
    CREATED,
    PAID
}
