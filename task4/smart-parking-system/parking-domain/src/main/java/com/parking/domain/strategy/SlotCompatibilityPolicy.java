package com.parking.domain.strategy;


import com.parking.domain.enums.SlotType;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.model.ParkingSlot;
import com.parking.domain.model.Vehicle;
public class SlotCompatibilityPolicy {
    public boolean isCompatible(VehicleType vehicle, SlotType slot) {
        return switch (vehicle) {
            case MOTORCYCLE -> slot == SlotType.MOTORCYCLE || slot == SlotType.COMPACT || slot == SlotType.LARGE;
            case COMPACT_CAR -> slot == SlotType.COMPACT || slot == SlotType.LARGE;
            case LARGE_SUV -> slot == SlotType.LARGE;
            case ELECTRIC_VEHICLE -> slot == SlotType.EV_CHARGING;
        };
    }
    public boolean isCompatible(Vehicle vehicle, ParkingSlot slot) {
        return slot.isAvailable() && isCompatible(vehicle.getVehicleType(), slot.getSlotType());
    }
    /** Smaller is a tighter fit; used by best-fit allocation. */
    public int slotSizeRank(SlotType slot) {
        return switch (slot) { case MOTORCYCLE -> 1; case COMPACT -> 2; case EV_CHARGING -> 3; case LARGE -> 4; };
    }
}
