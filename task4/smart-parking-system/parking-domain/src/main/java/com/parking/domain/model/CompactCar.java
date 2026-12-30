package com.parking.domain.model;


import com.parking.domain.enums.VehicleType;
import java.time.LocalDateTime;
import java.util.UUID;
public class CompactCar extends Vehicle {
    public CompactCar(String reg) { super(null, reg, null, null); }
    public CompactCar(UUID id, String reg, String owner, LocalDateTime created) { super(id, reg, owner, created); }
    @Override public VehicleType getVehicleType() { return VehicleType.COMPACT_CAR; }
}
