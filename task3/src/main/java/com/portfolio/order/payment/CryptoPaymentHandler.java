package com.portfolio.order.payment;

import java.math.BigDecimal;
import java.util.UUID;

public class CryptoPaymentHandler implements PaymentHandler {
    @Override
    public PaymentResult pay(String customerEmail, BigDecimal amount) {
        return new PaymentResult(true, "CRYPTO-" + UUID.randomUUID(), "Crypto payment confirmed");
    }
}
