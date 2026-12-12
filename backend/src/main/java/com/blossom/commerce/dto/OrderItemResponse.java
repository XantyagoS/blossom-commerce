package com.blossom.commerce.dto;

import com.blossom.commerce.model.OrderItem;

public record OrderItemResponse(
        Long productId,
        String productName,
        Money unitPrice,
        int quantity,
        Money lineTotal) {

    public static OrderItemResponse from(OrderItem item, String currency, int decimals) {
        return new OrderItemResponse(
                item.getProductId(),
                item.getProductName(),
                new Money(item.getUnitPrice(), currency, decimals),
                item.getQuantity(),
                new Money(item.getLineTotal(), currency, decimals));
    }
}
