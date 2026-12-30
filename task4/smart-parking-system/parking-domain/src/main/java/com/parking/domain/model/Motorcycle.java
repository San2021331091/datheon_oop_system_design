package com.parking.domain.model;


import com.parking.domain.enums.VehicleType;
import java.time.LocalDateTime;
import java.util.UUID;
public class Motorcycle extends Vehicle {
    public Motorcycle(String reg) { super(null, reg, null, null); }
    public Motorcycle(UUID id, String reg, String owner, LocalDateTime created) { super(id, reg, owner, created); }
    @Override public VehicleType getVehicleType() { return VehicleType.MOTORCYCLE; }
}
