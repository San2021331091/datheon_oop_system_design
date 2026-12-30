package com.portfolio.order.payment;

import java.math.BigDecimal;
import java.util.UUID;

public class UpiPaymentHandler implements PaymentHandler {
    @Override
    public PaymentResult pay(String customerEmail, BigDecimal amount) {
        return new PaymentResult(true, "UPI-" + UUID.randomUUID(), "UPI payment completed");
    }
}
