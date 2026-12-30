package com.portfolio.order.payment;

import java.math.BigDecimal;
import java.util.UUID;

public class PayPalPaymentHandler implements PaymentHandler {
    @Override
    public PaymentResult pay(String customerEmail, BigDecimal amount) {
        return new PaymentResult(true, "PP-" + UUID.randomUUID(), "PayPal capture completed");
    }
}
