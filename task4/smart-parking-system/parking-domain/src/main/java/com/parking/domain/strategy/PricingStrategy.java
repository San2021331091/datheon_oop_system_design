package com.parking.domain.strategy;


import com.parking.domain.enums.VehicleType;
import java.math.BigDecimal;
import java.time.Duration;
public interface PricingStrategy {
    BigDecimal calculateFee(VehicleType vehicleType, Duration parkingDuration, PricingPolicy policy);
    boolean appliesTo(PricingPolicy policy);
    BigDecimal multiplier(PricingPolicy policy);
}
