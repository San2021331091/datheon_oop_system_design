package com.parking.application.service;


import com.parking.application.port.ParkingPorts.PricingPort;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.exception.PricingRuleNotFoundException;
import com.parking.domain.strategy.*;
import com.parking.domain.valueobject.Money;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
@Service
public class PricingService {
    private final PricingPort pricingPort;
    private final ParkingFeeCalculator calculator = new ParkingFeeCalculator();
    private final PeakHourPricingStrategy peak = new PeakHourPricingStrategy(calculator);
    private final WeekendPricingStrategy weekend = new WeekendPricingStrategy(calculator);
    public PricingService(PricingPort pricingPort) { this.pricingPort = pricingPort; }

    public PricingPolicy policyFor(VehicleType type) {
        return pricingPort.findByVehicleType(type)
            .filter(PricingPolicy::active)
            .orElseThrow(() -> new PricingRuleNotFoundException("No active pricing rule for " + type + "."));
    }
    public List<PricingPolicy> allPolicies() { return pricingPort.findAll(); }
    public PricingPolicy updatePolicy(PricingPolicy policy) {
        if (policy.hourlyRate() == null || policy.hourlyRate().signum() < 0)
            throw new IllegalArgumentException("Hourly rate cannot be negative.");
        if (policy.peakMultiplier().signum() <= 0 || policy.weekendMultiplier().signum() <= 0)
            throw new IllegalArgumentException("Multipliers must be greater than zero.");
        return pricingPort.save(policy);
    }
    public record Quote(long billableHours, BigDecimal multiplier, BigDecimal fee) {}
    /** Multipliers apply to the hourly rate, then ceiling-hour billing; final amount rounded to 2 decimals. */
    public Quote quote(VehicleType type, BigDecimal hourlyRateSnapshot, LocalDateTime entry, LocalDateTime exit) {
        PricingPolicy base = policyFor(type).withTimes(entry, exit);
        PricingPolicy priced = new PricingPolicy(type, hourlyRateSnapshot, base.peakMultiplier(), base.weekendMultiplier(), true, entry, exit);
        BigDecimal multiplier = peak.multiplier(priced).multiply(weekend.multiplier(priced));
        Duration duration = Duration.between(entry, exit);
        BigDecimal fee = calculator.fee(duration, hourlyRateSnapshot, multiplier);
        return new Quote(calculator.billableHours(duration), Money.scale(multiplier), fee);
    }
}
