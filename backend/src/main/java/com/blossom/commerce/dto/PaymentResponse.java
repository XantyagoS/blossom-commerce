package com.blossom.commerce.dto;

import com.blossom.commerce.model.Order;
import com.blossom.commerce.model.PaymentMethod;
import java.time.Instant;

/**
 * Payment details of an order; {@code null} in {@link OrderResponse} until the order is paid.
 */
public record PaymentResponse(PaymentMethod method, String reference, Instant paidAt) {

    public static PaymentResponse from(Order order) {
        if (order.getPaidAt() == null) {
            return null;
        }
        return new PaymentResponse(order.getPaymentMethod(), order.getPaymentReference(), order.getPaidAt());
    }
}
