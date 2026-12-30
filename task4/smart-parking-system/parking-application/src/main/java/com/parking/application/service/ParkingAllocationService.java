package com.parking.application.service;


import com.parking.domain.enums.AllocationStrategyType;
import com.parking.domain.model.ParkingFloor;
import com.parking.domain.model.ParkingSlot;
import com.parking.domain.model.Vehicle;
import com.parking.domain.strategy.*;
import org.springframework.stereotype.Service;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
@Service
public class ParkingAllocationService {
    private final Map<AllocationStrategyType, ParkingAllocationStrategy> strategies = new EnumMap<>(AllocationStrategyType.class);
    public ParkingAllocationService(SlotCompatibilityPolicy policy) {
        strategies.put(AllocationStrategyType.NEAREST, new NearestSlotAllocationStrategy(policy));
        strategies.put(AllocationStrategyType.BEST_FIT, new BestFitAllocationStrategy(policy));
        strategies.put(AllocationStrategyType.LOAD_BALANCED, new LoadBalancedAllocationStrategy(policy));
    }
    public Optional<ParkingSlot> allocate(Vehicle vehicle, List<ParkingFloor> floors, AllocationStrategyType type) {
        return strategies.get(type == null ? AllocationStrategyType.NEAREST : type).allocate(vehicle, floors);
    }
}
