package com.portfolio.order.payment;

import org.springframework.stereotype.Component;

import com.portfolio.order.domain.PaymentMethod;

@Component
public class PaymentHandlerFactory {
    public PaymentHandler create(PaymentMethod method) {
        if (method == null) {
            throw new IllegalArgumentException("Payment method is required");
        }
        return switch (method) {
            case CREDIT_CARD -> new CreditCardPaymentHandler();
            case UPI -> new UpiPaymentHandler();
            case PAYPAL -> new PayPalPaymentHandler();
            case CRYPTO -> new CryptoPaymentHandler();
        };
    }
}
