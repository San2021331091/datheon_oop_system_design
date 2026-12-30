package com.portfolio.order.observer;

import java.time.Instant;
import java.util.UUID;

import com.portfolio.order.domain.OrderStatus;

public record OrderEvent(UUID orderId, OrderStatus status, Instant occurredAt) {
}
