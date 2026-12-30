package com.parking.application.service;


import com.parking.application.port.ParkingPorts.VehiclePort;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.factory.VehicleFactory;
import com.parking.domain.model.Vehicle;
import org.springframework.stereotype.Service;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;
@Service
public class VehicleService {
    private final VehiclePort vehicles; private final VehicleFactory factory = new VehicleFactory(); private final Clock clock;
    public VehicleService(VehiclePort vehicles, Clock clock) { this.vehicles = vehicles; this.clock = clock; }
    public Vehicle getOrCreate(String registration, VehicleType type, String ownerName) {
        String reg = registration == null ? "" : registration.trim().toUpperCase();
        return vehicles.findByRegistration(reg).orElseGet(() ->
            vehicles.save(factory.createVehicle(UUID.randomUUID(), type, reg, ownerName, LocalDateTime.now(clock))));
    }
}
