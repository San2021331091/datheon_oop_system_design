package com.parking.domain.strategy;


import com.parking.domain.enums.AllocationStrategyType;
import com.parking.domain.model.ParkingFloor;
import com.parking.domain.model.ParkingSlot;
import com.parking.domain.model.Vehicle;
import java.util.List;
import java.util.Optional;
public interface ParkingAllocationStrategy {
    Optional<ParkingSlot> allocate(Vehicle vehicle, List<ParkingFloor> floors);
    AllocationStrategyType type();
}
