package com.parking.domain.strategy;


import com.parking.domain.enums.AllocationStrategyType;
import com.parking.domain.model.*;
import java.util.*;
public class LoadBalancedAllocationStrategy implements ParkingAllocationStrategy {
    private final SlotCompatibilityPolicy policy;
    public LoadBalancedAllocationStrategy(SlotCompatibilityPolicy policy) { this.policy = policy; }
    @Override public Optional<ParkingSlot> allocate(Vehicle vehicle, List<ParkingFloor> floors) {
        return floors.stream()
            .filter(f -> f.getSlots().stream().anyMatch(s -> policy.isCompatible(vehicle, s)))
            .sorted(Comparator.comparingDouble(ParkingFloor::occupancyPercent).thenComparingInt(ParkingFloor::getFloorNumber))
            .flatMap(f -> f.getSlots().stream().sorted(Comparator.comparing(ParkingSlot::getSlotNumber)))
            .filter(s -> policy.isCompatible(vehicle, s)).findFirst();
    }
    @Override public AllocationStrategyType type() { return AllocationStrategyType.LOAD_BALANCED; }
}
