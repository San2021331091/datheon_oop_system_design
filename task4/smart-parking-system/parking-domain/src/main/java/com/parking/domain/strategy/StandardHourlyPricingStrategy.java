package com.parking.domain.strategy;


import com.parking.domain.enums.VehicleType;
import java.math.BigDecimal;
import java.time.Duration;
public class StandardHourlyPricingStrategy implements PricingStrategy {
    private final ParkingFeeCalculator calculator;
    public StandardHourlyPricingStrategy(ParkingFeeCalculator c) { this.calculator = c; }
    @Override public BigDecimal calculateFee(VehicleType t, Duration d, PricingPolicy p) {
        return calculator.fee(d, p.hourlyRate(), BigDecimal.ONE);
    }
    @Override public boolean appliesTo(PricingPolicy p) { return true; }
    @Override public BigDecimal multiplier(PricingPolicy p) { return BigDecimal.ONE; }
}
