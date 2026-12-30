package com.parking.domain.model;


import com.parking.domain.enums.VehicleType;
import java.time.LocalDateTime;
import java.util.UUID;
public class ElectricVehicle extends Vehicle {
    public ElectricVehicle(String reg) { super(null, reg, null, null); }
    public ElectricVehicle(UUID id, String reg, String owner, LocalDateTime created) { super(id, reg, owner, created); }
    @Override public VehicleType getVehicleType() { return VehicleType.ELECTRIC_VEHICLE; }
}
