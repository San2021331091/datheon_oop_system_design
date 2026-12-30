package com.parking.infrastructure.repository;

import com.parking.domain.enums.TicketStatus;
import com.parking.infrastructure.entity.Entities.ParkingTicketEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketRepo extends JpaRepository<ParkingTicketEntity, UUID> {
    Optional<ParkingTicketEntity> findByTicketNumber(String ticketNumber);

    Optional<ParkingTicketEntity> findByVehicleIdAndStatus(UUID vehicleId, TicketStatus status);

    List<ParkingTicketEntity> findByStatusOrderByEntryTimeDesc(TicketStatus status);

    long countByStatus(TicketStatus status);

    List<ParkingTicketEntity> findByStatusAndExitTimeBetweenOrderByExitTimeDesc(
            TicketStatus status, LocalDateTime from, LocalDateTime to);

    @Query("select t from ParkingTicketEntity t where (:search is null or lower(t.ticketNumber) like lower(concat('%',:search,'%')))")
    List<ParkingTicketEntity> search(@Param("search") String search);
}
