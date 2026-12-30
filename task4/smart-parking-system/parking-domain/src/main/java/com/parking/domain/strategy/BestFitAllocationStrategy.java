package com.parking.domain.strategy;


import com.parking.domain.enums.AllocationStrategyType;
import com.parking.domain.model.*;
import java.util.*;
public class BestFitAllocationStrategy implements ParkingAllocationStrategy {
    private final SlotCompatibilityPolicy policy;
    public BestFitAllocationStrategy(SlotCompatibilityPolicy policy) { this.policy = policy; }
    @Override public Optional<ParkingSlot> allocate(Vehicle vehicle, List<ParkingFloor> floors) {
        return floors.stream().flatMap(f -> f.getSlots().stream())
            .filter(s -> policy.isCompatible(vehicle, s))
            .min(Comparator.comparingInt((ParkingSlot s) -> policy.slotSizeRank(s.getSlotType()))
                .thenComparingInt(ParkingSlot::getFloorNumber).thenComparing(ParkingSlot::getSlotNumber));
    }
    @Override public AllocationStrategyType type() { return AllocationStrategyType.BEST_FIT; }
}
