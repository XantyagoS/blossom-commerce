package com.blossom.commerce.dto;

import com.blossom.commerce.config.CurrencyProperties;
import com.blossom.commerce.model.Cart;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CartResponse(
        UUID id,
        List<CartItemResponse> items,
        int totalItems,
        Money subtotal,
        Instant createdAt,
        Instant updatedAt) {

    public static CartResponse from(Cart cart, CurrencyProperties currency) {
        return new CartResponse(
                cart.getId(),
                cart.getItems().stream().map(item -> CartItemResponse.from(item, currency)).toList(),
                cart.getTotalItems(),
                Money.of(cart.getSubtotal(), currency),
                cart.getCreatedAt(),
                cart.getUpdatedAt());
    }
}
