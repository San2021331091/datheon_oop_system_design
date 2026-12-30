package com.finora.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity @DiscriminatorValue("SAVINGS")
public class SavingsAccount extends Account {
    @Column(precision = 9, scale = 8)
    private BigDecimal savingsRate;
    @Column(precision = 19, scale = 2)
    private BigDecimal minimumBalance;

    protected SavingsAccount() {}

    public SavingsAccount(String number, String holder, LocalDateTime created, BigDecimal rate, BigDecimal threshold) {
        super(number, holder, created);
        savingsRate = Money.annualRate(rate);
        minimumBalance = Money.nonNegative(threshold);
    }

    @Override public AccountType type() { return AccountType.SAVINGS; }
    @Override protected BigDecimal withdrawalFloor() { return minimumBalance; }
    @Override public BigDecimal monthlyInterest() {
        return interestAt(savingsRate);
    }

    @Override public BigDecimal monthlyFee() { return Money.ZERO; }

    @Override public void accrueInterest() {
        ensureActive();
        BigDecimal interest = monthlyInterest();
        if (interest.signum() > 0) deposit(interest);
    }

    @Override public BigDecimal deductFees() {
        ensureActive();
        return Money.ZERO;
    }

    public BigDecimal getSavingsRate() { return savingsRate; }
    public BigDecimal getMinimumBalance() { return minimumBalance; }
}
