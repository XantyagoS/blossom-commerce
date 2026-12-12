package com.blossom.commerce.dto;

import com.blossom.commerce.model.CartItem;
import com.blossom.commerce.model.Product;

public record CartItemResponse(
        Long productId,
        String productName,
        String imageUrl,
        Money unitPrice,
        int quantity,
        Money lineTotal,
        int availableStock) {

    public static CartItemResponse from(CartItem item) {
        Product product = item.getProduct();
        return new CartItemResponse(
                product.getId(),
                product.getName(),
                product.getImageUrl(),
                Money.of(product.getPrice()),
                item.getQuantity(),
                Money.of(item.getLineTotal()),
                product.getStock());
    }
}
