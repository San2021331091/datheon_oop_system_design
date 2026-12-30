package com.portfolio.notify.infrastructure.persistence;

import com.portfolio.notify.domain.NotificationChannel;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataChannelConfigurationRepository extends JpaRepository<ChannelConfigurationEntity, NotificationChannel> {
}
