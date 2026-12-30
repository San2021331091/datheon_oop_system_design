package com.parking.domain.factory;


import com.parking.domain.enums.VehicleType;
import com.parking.domain.model.*;
import java.time.LocalDateTime;
import java.util.UUID;
public class VehicleFactory {
    public Vehicle createVehicle(VehicleType type, String registrationNumber) {
        return createVehicle(null, type, registrationNumber, null, null);
    }
    public Vehicle createVehicle(UUID id, VehicleType type, String reg, String owner, LocalDateTime created) {
        return switch (type) {
            case MOTORCYCLE -> new Motorcycle(id, reg, owner, created);
            case COMPACT_CAR -> new CompactCar(id, reg, owner, created);
            case LARGE_SUV -> new LargeSUV(id, reg, owner, created);
            case ELECTRIC_VEHICLE -> new ElectricVehicle(id, reg, owner, created);
        };
    }
}
