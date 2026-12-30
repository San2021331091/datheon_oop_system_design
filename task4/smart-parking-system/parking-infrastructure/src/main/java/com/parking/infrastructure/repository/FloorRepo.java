package com.parking.infrastructure.repository;

import com.parking.infrastructure.entity.Entities.ParkingFloorEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FloorRepo extends JpaRepository<ParkingFloorEntity, UUID> {
    List<ParkingFloorEntity> findAllByOrderByFloorNumberAsc();
}
