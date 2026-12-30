package com.parking.domain.model;


import com.parking.domain.enums.VehicleType;
import com.parking.domain.exception.InvalidVehicleException;
import java.time.LocalDateTime;
import java.util.UUID;
public abstract class Vehicle {
    private final UUID id;
    private final String registrationNumber;
    private final String ownerName;
    private final LocalDateTime createdAt;
    protected Vehicle(UUID id, String registrationNumber, String ownerName, LocalDateTime createdAt) {
        if (registrationNumber == null || registrationNumber.isBlank())
            throw new InvalidVehicleException("Registration number is required.");
        String reg = registrationNumber.trim().toUpperCase();
        if (!reg.matches("[A-Z0-9][A-Z0-9-]{2,31}"))
            throw new InvalidVehicleException("Registration number must be 3-32 characters using letters, digits and hyphens.");
        this.id = id == null ? UUID.randomUUID() : id;
        this.registrationNumber = reg;
        this.ownerName = ownerName;
        this.createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }
    public abstract VehicleType getVehicleType();
    public UUID getId() { return id; }
    public String getRegistrationNumber() { return registrationNumber; }
    public String getOwnerName() { return ownerName; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
