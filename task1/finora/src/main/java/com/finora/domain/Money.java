package com.finora.domain;

import com.finora.exception.BankingException;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    public static final BigDecimal ZERO = new BigDecimal("0.00");
    private Money() {}

    public static BigDecimal balance(BigDecimal value) {
        if (value == null) throw new BankingException("Enter an amount.");
        BigDecimal rounded = value.setScale(2, RoundingMode.HALF_EVEN);
        if (rounded.precision() > 19) throw new BankingException("Amount exceeds the supported range.");
        return rounded;
    }

    public static BigDecimal positive(BigDecimal value) {
        BigDecimal amount = balance(value);
        if (amount.signum() <= 0) throw new BankingException("Amount must be at least 0.01.");
        return amount;
    }

    public static BigDecimal nonNegative(BigDecimal value) {
        if (value == null || value.signum() < 0) throw new BankingException("Expected a non-negative amount.");
        return balance(value);
    }

    public static BigDecimal annualRate(BigDecimal rate) {
        if (rate == null || rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0 || rate.scale() > 8) {
            throw new BankingException("Annual rate must be between 0 and 1 with at most 8 decimal places.");
        }
        return rate;
    }
}
