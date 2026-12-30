package com.finora.config;

import com.finora.domain.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@ConfigurationProperties("finora.policies")
public record Policies(BigDecimal savingsRate, BigDecimal savingsMinimum, BigDecimal overdraftLimit,
                       BigDecimal maintenanceFee, BigDecimal highYieldRate, BigDecimal qualifyingBalance) {
    public Policies {
        savingsRate = Money.annualRate(savingsRate);
        savingsMinimum = Money.nonNegative(savingsMinimum);
        overdraftLimit = Money.nonNegative(overdraftLimit);
        maintenanceFee = Money.nonNegative(maintenanceFee);
        highYieldRate = Money.annualRate(highYieldRate);
        qualifyingBalance = Money.nonNegative(qualifyingBalance);
    }

    public Account open(AccountType type, String number, String holder, LocalDateTime time) {
        return switch (type) {
            case SAVINGS -> new SavingsAccount(number, holder, time, savingsRate, savingsMinimum);
            case CHECKING -> new CheckingAccount(number, holder, time, overdraftLimit, maintenanceFee);
            case HIGH_YIELD -> new HighYieldAccount(number, holder, time, highYieldRate, qualifyingBalance);
        };
    }
}
