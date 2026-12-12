package com.blossom.commerce.dto;

import com.blossom.commerce.config.CurrencyProperties;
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

    public static CartItemResponse from(CartItem item, CurrencyProperties currency) {
        Product product = item.getProduct();
        return new CartItemResponse(
                product.getId(),
                product.getName(),
                product.getImageUrl(),
                Money.of(product.getPrice(), currency),
                item.getQuantity(),
                Money.of(item.getLineTotal(), currency),
                product.getStock());
    }
}
