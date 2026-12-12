package com.blossom.commerce.dto;

import com.blossom.commerce.model.Cart;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CartResponse(
        UUID id,
        List<CartItemResponse> items,
        int totalItems,
        BigDecimal subtotal,
        Instant createdAt,
        Instant updatedAt) {

    public static CartResponse from(Cart cart) {
        return new CartResponse(
                cart.getId(),
                cart.getItems().stream().map(CartItemResponse::from).toList(),
                cart.getTotalItems(),
                cart.getSubtotal(),
                cart.getCreatedAt(),
                cart.getUpdatedAt());
    }
}
