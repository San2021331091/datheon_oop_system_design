package com.portfolio.order.application;

import java.math.BigDecimal;

import com.portfolio.order.domain.PaymentMethod;

public record CreateOrderCommand(String customerEmail, BigDecimal amount, PaymentMethod paymentMethod) {
}
