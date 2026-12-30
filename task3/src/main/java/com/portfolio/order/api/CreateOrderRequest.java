package com.portfolio.order.api;

import java.math.BigDecimal;

import com.portfolio.order.domain.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;

public record CreateOrderRequest(
        @Email @NotNull String customerEmail,
        @NotNull @DecimalMin("0.01") BigDecimal amount,
        @NotNull PaymentMethod paymentMethod
) {
}
