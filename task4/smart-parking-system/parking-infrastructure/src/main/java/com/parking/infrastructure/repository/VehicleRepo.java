package com.parking.infrastructure.repository;

import com.parking.infrastructure.entity.Entities.VehicleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VehicleRepo extends JpaRepository<VehicleEntity, UUID> {
    Optional<VehicleEntity> findByRegistrationNumber(String registrationNumber);
}
