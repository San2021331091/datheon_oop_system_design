package com.parking.application;

import com.parking.application.port.ParkingPorts.PricingPort;
import com.parking.application.service.PricingService;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.exception.PricingRuleNotFoundException;
import com.parking.domain.strategy.PricingPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PricingServiceTest {

    private PricingPort pricingPort;
    private PricingService pricing;

    @BeforeEach
    void setUp() {
        pricingPort = mock(PricingPort.class);
        pricing = new PricingService(pricingPort);
    }

    private PricingPolicy policy(VehicleType type, boolean active) {
        return new PricingPolicy(type, new BigDecimal("50.00"), new BigDecimal("1.5000"),
                new BigDecimal("1.2500"), active);
    }

    @Test
    void missingPricingRuleThrows() {
        when(pricingPort.findByVehicleType(VehicleType.LARGE_SUV)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pricing.policyFor(VehicleType.LARGE_SUV))
                .isInstanceOf(PricingRuleNotFoundException.class)
                .hasMessageContaining("LARGE_SUV");
    }

    @Test
    void inactivePricingRuleThrows() {
        when(pricingPort.findByVehicleType(VehicleType.MOTORCYCLE))
                .thenReturn(Optional.of(policy(VehicleType.MOTORCYCLE, false)));

        assertThatThrownBy(() -> pricing.policyFor(VehicleType.MOTORCYCLE))
                .isInstanceOf(PricingRuleNotFoundException.class);
    }

    @Test
    void quoteWithoutPeakOrWeekendChargesCeilingHoursAtSnapshotRate() {
        when(pricingPort.findByVehicleType(VehicleType.COMPACT_CAR))
                .thenReturn(Optional.of(policy(VehicleType.COMPACT_CAR, true)));
        // Monday 10:30 -> 12:00 is 90 minutes, off-peak: 2 hours x snapshot rate 40 = 80.
        PricingService.Quote quote = pricing.quote(VehicleType.COMPACT_CAR, new BigDecimal("40.00"),
                LocalDateTime.of(2026, 12, 28, 10, 30), LocalDateTime.of(2026, 12, 28, 12, 0));

        assertThat(quote.billableHours()).isEqualTo(2);
        assertThat(quote.multiplier()).isEqualByComparingTo(BigDecimal.ONE);
        assertThat(quote.fee()).isEqualByComparingTo("80.00");
    }

    @Test
    void quoteCombinesPeakAndWeekendMultipliers() {
        when(pricingPort.findByVehicleType(VehicleType.COMPACT_CAR))
                .thenReturn(Optional.of(policy(VehicleType.COMPACT_CAR, true)));
        // Saturday 17:00 -> 18:01 is 61 minutes at peak time on a weekend:
        // 2 billable hours x 50 x 1.5 (peak) x 1.25 (weekend) = 187.50.
        PricingService.Quote quote = pricing.quote(VehicleType.COMPACT_CAR, new BigDecimal("50.00"),
                LocalDateTime.of(2026, 12, 26, 17, 0), LocalDateTime.of(2026, 12, 26, 18, 1));

        assertThat(quote.billableHours()).isEqualTo(2);
        assertThat(quote.fee()).isEqualByComparingTo("187.50");
    }
}
