package com.portfolio.order.payment;

import java.math.BigDecimal;
import java.util.UUID;

public class CreditCardPaymentHandler implements PaymentHandler {
    @Override
    public PaymentResult pay(String customerEmail, BigDecimal amount) {
        return new PaymentResult(true, "CC-" + UUID.randomUUID(), "Credit card authorized");
    }
}
