package com.portfolio.order.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.portfolio.order.domain.Order;
import com.portfolio.order.domain.OrderStatus;
import com.portfolio.order.domain.PaymentMethod;

public record OrderResponse(UUID id, String customerEmail, BigDecimal amount,
                            PaymentMethod paymentMethod, OrderStatus status,
                            Instant createdAt, Instant updatedAt) {
    public static OrderResponse from(Order order) {
        return new OrderResponse(order.getId(), order.getCustomerEmail(), order.getAmount(),
                order.getPaymentMethod(), order.getStatus(),
                order.getCreatedAt(), order.getUpdatedAt());
    }
}
