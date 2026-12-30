package com.parking.infrastructure.repository;

import com.parking.infrastructure.entity.Entities.TicketCounterEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CounterRepo extends JpaRepository<TicketCounterEntity, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from TicketCounterEntity c where c.id = :id")
    Optional<TicketCounterEntity> lockById(@Param("id") int id);
}
