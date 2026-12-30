package com.parking.domain.model;


import com.parking.domain.enums.VehicleType;
import java.time.LocalDateTime;
import java.util.UUID;
public class LargeSUV extends Vehicle {
    public LargeSUV(String reg) { super(null, reg, null, null); }
    public LargeSUV(UUID id, String reg, String owner, LocalDateTime created) { super(id, reg, owner, created); }
    @Override public VehicleType getVehicleType() { return VehicleType.LARGE_SUV; }
}
