package com.parking.domain.strategy;


import com.parking.domain.enums.VehicleType;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalTime;
public class PeakHourPricingStrategy implements PricingStrategy {
    private final ParkingFeeCalculator calculator;
    public PeakHourPricingStrategy(ParkingFeeCalculator c) { this.calculator = c; }
    /** Peak windows: 08:00-10:00 and 17:00-20:00, judged by exit time (entry time as fallback). */
    @Override public boolean appliesTo(PricingPolicy p) {
        var when = p.exitTime() != null ? p.exitTime() : p.entryTime();
        if (when == null) return false;
        LocalTime t = when.toLocalTime();
        return (!t.isBefore(LocalTime.of(8,0)) && t.isBefore(LocalTime.of(10,0)))
            || (!t.isBefore(LocalTime.of(17,0)) && t.isBefore(LocalTime.of(20,0)));
    }
    @Override public BigDecimal multiplier(PricingPolicy p) { return appliesTo(p) ? p.peakMultiplier() : BigDecimal.ONE; }
    @Override public BigDecimal calculateFee(VehicleType t, Duration d, PricingPolicy p) {
        return calculator.fee(d, p.hourlyRate(), multiplier(p));
    }
}
