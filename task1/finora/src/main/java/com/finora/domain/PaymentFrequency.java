package com.finora.domain;

import java.time.LocalDate;
import java.time.YearMonth;

public enum PaymentFrequency {
    WEEKLY("Weekly"), MONTHLY("Monthly");

    private final String label;
    PaymentFrequency(String label) { this.label = label; }

    public LocalDate next(LocalDate date, int monthlyDay) {
        if (this == WEEKLY) return date.plusWeeks(1);
        YearMonth nextMonth = YearMonth.from(date).plusMonths(1);
        return nextMonth.atDay(Math.min(monthlyDay, nextMonth.lengthOfMonth()));
    }

    @Override public String toString() { return label; }
}
