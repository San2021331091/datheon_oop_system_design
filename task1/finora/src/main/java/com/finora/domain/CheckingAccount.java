package com.finora.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity @DiscriminatorValue("CHECKING")
public class CheckingAccount extends Account {
    @Column(precision = 19, scale = 2)
    private BigDecimal overdraftLimit;
    @Column(precision = 19, scale = 2)
    private BigDecimal maintenanceFee;

    protected CheckingAccount() {}

    public CheckingAccount(String number, String holder, LocalDateTime created, BigDecimal limit, BigDecimal fee) {
        super(number, holder, created);
        overdraftLimit = Money.nonNegative(limit);
        maintenanceFee = Money.nonNegative(fee);
    }

    @Override public AccountType type() { return AccountType.CHECKING; }
    @Override protected BigDecimal withdrawalFloor() { return overdraftLimit.negate(); }
    @Override public BigDecimal monthlyInterest() { return Money.ZERO; }
    @Override public BigDecimal monthlyFee() { return maintenanceFee; }
    @Override public void accrueInterest() { ensureActive(); }

    @Override public BigDecimal deductFees() {
        ensureActive();
        if (maintenanceFee.signum() > 0) withdraw(maintenanceFee);
        return maintenanceFee;
    }

    public BigDecimal getOverdraftLimit() { return overdraftLimit; }
    public BigDecimal getMaintenanceFee() { return maintenanceFee; }
}
