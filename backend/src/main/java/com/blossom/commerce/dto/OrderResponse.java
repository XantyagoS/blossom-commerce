package com.blossom.commerce.dto;

import com.blossom.commerce.model.Order;
import com.blossom.commerce.model.OrderStatus;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        OrderStatus status,
        Long customerId,
        String customerName,
        String customerEmail,
        String shippingAddress,
        List<OrderItemResponse> items,
        int totalItems,
        Money total,
        PaymentResponse payment,
        Instant createdAt) {

    public static OrderResponse from(Order order) {
        String currency = order.getCurrency();
        int decimals = order.getCurrencyDecimals();
        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                order.getCustomer() == null ? null : order.getCustomer().getId(),
                order.getCustomerName(),
                order.getCustomerEmail(),
                order.getShippingAddress(),
                order.getItems().stream().map(item -> OrderItemResponse.from(item, currency, decimals)).toList(),
                order.getTotalItems(),
                new Money(order.getTotal(), currency, decimals),
                PaymentResponse.from(order),
                order.getCreatedAt());
    }
}
