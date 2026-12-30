package com.parking.domain.strategy;


import com.parking.domain.enums.VehicleType;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
public class WeekendPricingStrategy implements PricingStrategy {
    private final ParkingFeeCalculator calculator;
    public WeekendPricingStrategy(ParkingFeeCalculator c) { this.calculator = c; }
    @Override public boolean appliesTo(PricingPolicy p) {
        var when = p.exitTime() != null ? p.exitTime() : p.entryTime();
        if (when == null) return false;
        DayOfWeek d = when.getDayOfWeek();
        return d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY;
    }
    @Override public BigDecimal multiplier(PricingPolicy p) { return appliesTo(p) ? p.weekendMultiplier() : BigDecimal.ONE; }
    @Override public BigDecimal calculateFee(VehicleType t, Duration d, PricingPolicy p) {
        return calculator.fee(d, p.hourlyRate(), multiplier(p));
    }
}
