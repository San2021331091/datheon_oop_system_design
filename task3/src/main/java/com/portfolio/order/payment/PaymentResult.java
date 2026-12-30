package com.portfolio.order.payment;

public record PaymentResult(boolean successful, String transactionId, String message) {
}
