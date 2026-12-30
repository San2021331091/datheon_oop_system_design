package com.parking.infrastructure.repository;

import com.parking.infrastructure.entity.Entities.ParkingSlotEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SlotRepo extends JpaRepository<ParkingSlotEntity, UUID> {
    List<ParkingSlotEntity> findAllByOrderBySlotNumberAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ParkingSlotEntity s where s.id = :id")
    Optional<ParkingSlotEntity> lockById(@Param("id") UUID id);
}
