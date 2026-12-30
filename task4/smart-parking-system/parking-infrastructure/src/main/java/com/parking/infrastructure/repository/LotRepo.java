package com.parking.infrastructure.repository;

import com.parking.infrastructure.entity.Entities.ParkingLotEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface LotRepo extends JpaRepository<ParkingLotEntity, UUID> {
}
