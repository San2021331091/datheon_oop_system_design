package com.parking.domain;

import com.parking.domain.enums.AllocationStrategyType;
import com.parking.domain.enums.SlotStatus;
import com.parking.domain.enums.SlotType;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.factory.VehicleFactory;
import com.parking.domain.model.ParkingFloor;
import com.parking.domain.model.ParkingSlot;
import com.parking.domain.model.Vehicle;
import com.parking.domain.strategy.BestFitAllocationStrategy;
import com.parking.domain.strategy.LoadBalancedAllocationStrategy;
import com.parking.domain.strategy.NearestSlotAllocationStrategy;
import com.parking.domain.strategy.ParkingAllocationStrategy;
import com.parking.domain.strategy.SlotCompatibilityPolicy;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class AllocationStrategyTest {

    private final SlotCompatibilityPolicy policy = new SlotCompatibilityPolicy();
    private final VehicleFactory vehicles = new VehicleFactory();
    private final ParkingAllocationStrategy nearest = new NearestSlotAllocationStrategy(policy);
    private final ParkingAllocationStrategy bestFit = new BestFitAllocationStrategy(policy);
    private final ParkingAllocationStrategy loadBalanced = new LoadBalancedAllocationStrategy(policy);

    private Vehicle vehicle(VehicleType type) {
        return vehicles.createVehicle(type, "REG-" + type.ordinal() + "001");
    }

    private ParkingSlot slot(int floor, String number, SlotType type, SlotStatus status) {
        return new ParkingSlot(UUID.randomUUID(), UUID.randomUUID(), floor, number, type, status,
                type == SlotType.EV_CHARGING, 0);
    }

    private ParkingSlot available(int floor, String number, SlotType type) {
        return slot(floor, number, type, SlotStatus.AVAILABLE);
    }

    private ParkingFloor floor(int number, ParkingSlot... slots) {
        return new ParkingFloor(UUID.randomUUID(), number, List.of(slots));
    }

    static Stream<ParkingAllocationStrategy> allStrategies() {
        SlotCompatibilityPolicy policy = new SlotCompatibilityPolicy();
        return Stream.of(new NearestSlotAllocationStrategy(policy),
                new BestFitAllocationStrategy(policy),
                new LoadBalancedAllocationStrategy(policy));
    }

    @Test
    void strategyTypesAreReported() {
        assertThat(nearest.type()).isEqualTo(AllocationStrategyType.NEAREST);
        assertThat(bestFit.type()).isEqualTo(AllocationStrategyType.BEST_FIT);
        assertThat(loadBalanced.type()).isEqualTo(AllocationStrategyType.LOAD_BALANCED);
    }

    @Nested
    class Nearest {

        @Test
        void picksLowestFloorThenLowestSlotNumber() {
            ParkingSlot floor2 = available(2, "C-001", SlotType.COMPACT);
            ParkingSlot floor1Later = available(1, "C-002", SlotType.COMPACT);
            ParkingSlot floor1First = available(1, "C-001", SlotType.COMPACT);
            // Floors deliberately supplied out of order.
            List<ParkingFloor> floors = List.of(floor(2, floor2), floor(1, floor1Later, floor1First));

            Optional<ParkingSlot> chosen = nearest.allocate(vehicle(VehicleType.COMPACT_CAR), floors);

            assertThat(chosen).containsSame(floor1First);
        }

        @Test
        void skipsOccupiedAndOutOfServiceSlots() {
            ParkingSlot occupied = slot(1, "C-001", SlotType.COMPACT, SlotStatus.OCCUPIED);
            ParkingSlot outOfService = slot(1, "C-002", SlotType.COMPACT, SlotStatus.OUT_OF_SERVICE);
            ParkingSlot free = available(1, "C-003", SlotType.COMPACT);

            Optional<ParkingSlot> chosen = nearest.allocate(vehicle(VehicleType.COMPACT_CAR),
                    List.of(floor(1, occupied, outOfService, free)));

            assertThat(chosen).containsSame(free);
        }

        @Test
        void largeSuvOnlyGetsLargeSlot() {
            ParkingSlot compact = available(1, "C-001", SlotType.COMPACT);
            ParkingSlot large = available(2, "L-001", SlotType.LARGE);

            Optional<ParkingSlot> chosen = nearest.allocate(vehicle(VehicleType.LARGE_SUV),
                    List.of(floor(1, compact), floor(2, large)));

            assertThat(chosen).containsSame(large);
        }

        @Test
        void electricVehicleOnlyGetsChargingSlot() {
            ParkingSlot large = available(1, "L-001", SlotType.LARGE);
            ParkingSlot charging = available(1, "EV-001", SlotType.EV_CHARGING);

            Optional<ParkingSlot> chosen = nearest.allocate(vehicle(VehicleType.ELECTRIC_VEHICLE),
                    List.of(floor(1, large, charging)));

            assertThat(chosen).containsSame(charging);
        }
    }

    @Nested
    class BestFit {

        @Test
        void motorcyclePrefersMotorcycleSlotOverNearerLargeSlot() {
            ParkingSlot large = available(1, "L-001", SlotType.LARGE);
            ParkingSlot compact = available(1, "C-001", SlotType.COMPACT);
            ParkingSlot motorcycle = available(2, "M-001", SlotType.MOTORCYCLE);

            Optional<ParkingSlot> chosen = bestFit.allocate(vehicle(VehicleType.MOTORCYCLE),
                    List.of(floor(1, large, compact), floor(2, motorcycle)));

            assertThat(chosen).containsSame(motorcycle);
        }

        @Test
        void compactCarPrefersCompactSlotOnHigherFloorOverLargeSlot() {
            ParkingSlot large = available(1, "L-001", SlotType.LARGE);
            ParkingSlot compact = available(3, "C-009", SlotType.COMPACT);

            Optional<ParkingSlot> chosen = bestFit.allocate(vehicle(VehicleType.COMPACT_CAR),
                    List.of(floor(1, large), floor(3, compact)));

            assertThat(chosen).containsSame(compact);
        }

        @Test
        void fallsBackToLargerSlotWhenTightestFitIsOccupied() {
            ParkingSlot occupiedMotorcycle = slot(1, "M-001", SlotType.MOTORCYCLE, SlotStatus.OCCUPIED);
            ParkingSlot outOfServiceCompact = slot(1, "C-001", SlotType.COMPACT, SlotStatus.OUT_OF_SERVICE);
            ParkingSlot large = available(1, "L-001", SlotType.LARGE);

            Optional<ParkingSlot> chosen = bestFit.allocate(vehicle(VehicleType.MOTORCYCLE),
                    List.of(floor(1, occupiedMotorcycle, outOfServiceCompact, large)));

            assertThat(chosen).containsSame(large);
        }

        @Test
        void tiesOnSlotTypeBreakByFloorThenSlotNumber() {
            ParkingSlot floor2 = available(2, "C-001", SlotType.COMPACT);
            ParkingSlot floor1Later = available(1, "C-002", SlotType.COMPACT);
            ParkingSlot floor1First = available(1, "C-001", SlotType.COMPACT);

            Optional<ParkingSlot> chosen = bestFit.allocate(vehicle(VehicleType.COMPACT_CAR),
                    List.of(floor(2, floor2), floor(1, floor1Later, floor1First)));

            assertThat(chosen).containsSame(floor1First);
        }

        @Test
        void largeSuvOnlyGetsLargeSlotAndEvOnlyGetsChargingSlot() {
            ParkingSlot compact = available(1, "C-001", SlotType.COMPACT);
            ParkingSlot large = available(1, "L-001", SlotType.LARGE);
            ParkingSlot charging = available(1, "EV-001", SlotType.EV_CHARGING);
            List<ParkingFloor> floors = List.of(floor(1, compact, large, charging));

            assertThat(bestFit.allocate(vehicle(VehicleType.LARGE_SUV), floors)).containsSame(large);
            assertThat(bestFit.allocate(vehicle(VehicleType.ELECTRIC_VEHICLE), floors)).containsSame(charging);
        }
    }

    @Nested
    class LoadBalanced {

        @Test
        void picksLeastOccupiedFloorEvenWhenItIsHigher() {
            // Floor 1 is 75% occupied, floor 2 is empty.
            ParkingSlot floor1Free = available(1, "C-004", SlotType.COMPACT);
            ParkingFloor busy = floor(1,
                    slot(1, "C-001", SlotType.COMPACT, SlotStatus.OCCUPIED),
                    slot(1, "C-002", SlotType.COMPACT, SlotStatus.OCCUPIED),
                    slot(1, "C-003", SlotType.COMPACT, SlotStatus.OCCUPIED),
                    floor1Free);
            ParkingSlot floor2First = available(2, "C-001", SlotType.COMPACT);
            ParkingFloor quiet = floor(2, floor2First, available(2, "C-002", SlotType.COMPACT));

            Optional<ParkingSlot> chosen = loadBalanced.allocate(vehicle(VehicleType.COMPACT_CAR),
                    List.of(busy, quiet));

            assertThat(chosen).containsSame(floor2First);
        }

        @Test
        void tieOnOccupancyPicksLowerFloor() {
            ParkingSlot floor1 = available(1, "C-001", SlotType.COMPACT);
            ParkingSlot floor2 = available(2, "C-001", SlotType.COMPACT);

            Optional<ParkingSlot> chosen = loadBalanced.allocate(vehicle(VehicleType.COMPACT_CAR),
                    List.of(floor(2, floor2), floor(1, floor1)));

            assertThat(chosen).containsSame(floor1);
        }

        @Test
        void skipsOccupiedAndOutOfServiceSlotsOnChosenFloor() {
            ParkingFloor only = floor(1,
                    slot(1, "C-001", SlotType.COMPACT, SlotStatus.OCCUPIED),
                    slot(1, "C-002", SlotType.COMPACT, SlotStatus.OUT_OF_SERVICE),
                    available(1, "C-003", SlotType.COMPACT));

            Optional<ParkingSlot> chosen = loadBalanced.allocate(vehicle(VehicleType.COMPACT_CAR), List.of(only));

            assertThat(chosen).get().extracting(ParkingSlot::getSlotNumber).isEqualTo("C-003");
        }

        @Test
        void largeSuvOnlyGetsLargeSlotAndEvOnlyGetsChargingSlot() {
            // The emptier floor has no slot either vehicle can use.
            ParkingFloor emptyCompactFloor = floor(1, available(1, "C-001", SlotType.COMPACT));
            ParkingSlot large = available(2, "L-001", SlotType.LARGE);
            ParkingSlot charging = available(2, "EV-001", SlotType.EV_CHARGING);
            ParkingFloor mixed = floor(2,
                    slot(2, "C-001", SlotType.COMPACT, SlotStatus.OCCUPIED), large, charging);

            assertThat(loadBalanced.allocate(vehicle(VehicleType.LARGE_SUV),
                    List.of(emptyCompactFloor, mixed))).containsSame(large);
            assertThat(loadBalanced.allocate(vehicle(VehicleType.ELECTRIC_VEHICLE),
                    List.of(emptyCompactFloor, mixed))).containsSame(charging);
        }
    }

    @ParameterizedTest
    @MethodSource("allStrategies")
    void noSuitableSlotReturnsEmpty(ParkingAllocationStrategy strategy) {
        List<ParkingFloor> floors = List.of(floor(1,
                slot(1, "L-001", SlotType.LARGE, SlotStatus.OCCUPIED),
                slot(1, "EV-001", SlotType.EV_CHARGING, SlotStatus.OUT_OF_SERVICE),
                available(1, "C-001", SlotType.COMPACT)));

        assertThat(strategy.allocate(vehicle(VehicleType.LARGE_SUV), floors)).isEmpty();
        assertThat(strategy.allocate(vehicle(VehicleType.ELECTRIC_VEHICLE), floors)).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("allStrategies")
    void emptyLotReturnsEmpty(ParkingAllocationStrategy strategy) {
        assertThat(strategy.allocate(vehicle(VehicleType.COMPACT_CAR), List.of())).isEmpty();
        assertThat(strategy.allocate(vehicle(VehicleType.COMPACT_CAR), List.of(floor(1)))).isEmpty();
    }
}
