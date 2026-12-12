package com.blossom.commerce.dto;

import com.blossom.commerce.model.Order;
import com.blossom.commerce.model.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        OrderStatus status,
        String customerName,
        String customerEmail,
        String shippingAddress,
        List<OrderItemResponse> items,
        int totalItems,
        BigDecimal total,
        Instant createdAt) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                order.getCustomerName(),
                order.getCustomerEmail(),
                order.getShippingAddress(),
                order.getItems().stream().map(OrderItemResponse::from).toList(),
                order.getTotalItems(),
                order.getTotal(),
                order.getCreatedAt());
    }
}
