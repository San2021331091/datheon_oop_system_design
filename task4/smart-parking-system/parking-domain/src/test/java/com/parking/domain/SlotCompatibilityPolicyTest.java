package com.parking.domain;

import com.parking.domain.enums.SlotStatus;
import com.parking.domain.enums.SlotType;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.factory.VehicleFactory;
import com.parking.domain.model.ParkingSlot;
import com.parking.domain.model.Vehicle;
import com.parking.domain.strategy.SlotCompatibilityPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SlotCompatibilityPolicyTest {

    private final SlotCompatibilityPolicy policy = new SlotCompatibilityPolicy();
    private final VehicleFactory vehicles = new VehicleFactory();

    /** Full 4x4 vehicle-type / slot-type compatibility matrix. */
    @ParameterizedTest(name = "{0} in {1} slot -> {2}")
    @CsvSource({
            "MOTORCYCLE,       MOTORCYCLE,  true",
            "MOTORCYCLE,       COMPACT,     true",
            "MOTORCYCLE,       LARGE,       true",
            "MOTORCYCLE,       EV_CHARGING, false",
            "COMPACT_CAR,      MOTORCYCLE,  false",
            "COMPACT_CAR,      COMPACT,     true",
            "COMPACT_CAR,      LARGE,       true",
            "COMPACT_CAR,      EV_CHARGING, false",
            "LARGE_SUV,        MOTORCYCLE,  false",
            "LARGE_SUV,        COMPACT,     false",
            "LARGE_SUV,        LARGE,       true",
            "LARGE_SUV,        EV_CHARGING, false",
            "ELECTRIC_VEHICLE, MOTORCYCLE,  false",
            "ELECTRIC_VEHICLE, COMPACT,     false",
            "ELECTRIC_VEHICLE, LARGE,       false",
            "ELECTRIC_VEHICLE, EV_CHARGING, true"
    })
    void compatibilityMatrix(VehicleType vehicleType, SlotType slotType, boolean expected) {
        assertThat(policy.isCompatible(vehicleType, slotType)).isEqualTo(expected);
    }

    @Test
    void availableCompatibleSlotIsCompatibleForVehicle() {
        Vehicle suv = vehicles.createVehicle(VehicleType.LARGE_SUV, "SUV-1001");
        ParkingSlot large = slot(SlotType.LARGE, SlotStatus.AVAILABLE);

        assertThat(policy.isCompatible(suv, large)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = SlotStatus.class, names = {"OCCUPIED", "RESERVED", "OUT_OF_SERVICE"})
    void nonAvailableSlotIsNeverCompatible(SlotStatus status) {
        Vehicle car = vehicles.createVehicle(VehicleType.COMPACT_CAR, "CAR-1001");
        ParkingSlot compact = slot(SlotType.COMPACT, status);

        assertThat(policy.isCompatible(car, compact)).isFalse();
    }

    @Test
    void slotSizeRankOrdersTightestFitFirst() {
        assertThat(policy.slotSizeRank(SlotType.MOTORCYCLE))
                .isLessThan(policy.slotSizeRank(SlotType.COMPACT));
        assertThat(policy.slotSizeRank(SlotType.COMPACT))
                .isLessThan(policy.slotSizeRank(SlotType.EV_CHARGING));
        assertThat(policy.slotSizeRank(SlotType.EV_CHARGING))
                .isLessThan(policy.slotSizeRank(SlotType.LARGE));
    }

    private ParkingSlot slot(SlotType type, SlotStatus status) {
        return new ParkingSlot(UUID.randomUUID(), UUID.randomUUID(), 1, "X-001", type, status,
                type == SlotType.EV_CHARGING, 0);
    }
}
