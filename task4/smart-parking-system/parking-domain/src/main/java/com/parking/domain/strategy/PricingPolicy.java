package com.parking.domain.strategy;


import com.parking.domain.enums.VehicleType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
public record PricingPolicy(VehicleType vehicleType, BigDecimal hourlyRate, BigDecimal peakMultiplier,
                            BigDecimal weekendMultiplier, boolean active, LocalDateTime entryTime, LocalDateTime exitTime) {
    public PricingPolicy(VehicleType t, BigDecimal rate, BigDecimal peak, BigDecimal weekend, boolean active) {
        this(t, rate, peak, weekend, active, null, null);
    }
    public PricingPolicy withTimes(LocalDateTime entry, LocalDateTime exit) {
        return new PricingPolicy(vehicleType, hourlyRate, peakMultiplier, weekendMultiplier, active, entry, exit);
    }
}
