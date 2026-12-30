package com.finora.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity @DiscriminatorValue("HIGH_YIELD")
public class HighYieldAccount extends Account {
    @Column(precision = 9, scale = 8)
    private BigDecimal highYieldRate;
    @Column(precision = 19, scale = 2)
    private BigDecimal qualifyingBalance;

    protected HighYieldAccount() {}

    public HighYieldAccount(String number, String holder, LocalDateTime created, BigDecimal rate, BigDecimal threshold) {
        super(number, holder, created);
        highYieldRate = Money.annualRate(rate);
        qualifyingBalance = Money.nonNegative(threshold);
    }

    @Override public AccountType type() { return AccountType.HIGH_YIELD; }
    @Override protected BigDecimal withdrawalFloor() { return Money.ZERO; }
    @Override public BigDecimal monthlyInterest() {
        return getBalance().compareTo(qualifyingBalance) >= 0 ? interestAt(highYieldRate) : Money.ZERO;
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

    public BigDecimal getHighYieldRate() { return highYieldRate; }
    public BigDecimal getQualifyingBalance() { return qualifyingBalance; }
}
