package com.portfolio.order.payment;

import java.math.BigDecimal;

public interface PaymentHandler {
    PaymentResult pay(String customerEmail, BigDecimal amount);
}
