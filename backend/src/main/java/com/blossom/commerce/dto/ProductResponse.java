package com.blossom.commerce.dto;

import com.blossom.commerce.config.CurrencyProperties;
import com.blossom.commerce.model.Product;
import java.time.Instant;

public record ProductResponse(
        Long id,
        String name,
        String description,
        Money price,
        int stock,
        String category,
        String imageUrl,
        Instant createdAt,
        Instant updatedAt) {

    public static ProductResponse from(Product product, CurrencyProperties currency) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                Money.of(product.getPrice(), currency),
                product.getStock(),
                product.getCategory(),
                product.getImageUrl(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }
}
