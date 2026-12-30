package com.parking.domain.strategy;


import com.parking.domain.valueobject.Money;
import java.math.BigDecimal;
import java.time.Duration;
public class ParkingFeeCalculator {
    public long billableHours(Duration duration) {
        long minutes = Math.max(1, duration.toMinutes());
        return (minutes + 59) / 60;
    }
    /** Multipliers apply to the hourly rate; the final amount is rounded to 2 decimals. */
    public BigDecimal fee(Duration duration, BigDecimal hourlyRate, BigDecimal multiplier) {
        return Money.scale(hourlyRate.multiply(multiplier).multiply(BigDecimal.valueOf(billableHours(duration))));
    }
}
