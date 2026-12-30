package com.parking.infrastructure.repository;

import com.parking.infrastructure.entity.Entities.AppSettingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettingRepo extends JpaRepository<AppSettingEntity, String> {
}
