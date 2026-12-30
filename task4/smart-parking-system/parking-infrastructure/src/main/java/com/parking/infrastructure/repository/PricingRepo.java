package com.parking.infrastructure.repository;

import com.parking.domain.enums.VehicleType;
import com.parking.infrastructure.entity.Entities.PricingRuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PricingRepo extends JpaRepository<PricingRuleEntity, UUID> {
    Optional<PricingRuleEntity> findByVehicleType(VehicleType type);
}
