package com.portfolio.notify.infrastructure.persistence;

import com.portfolio.notify.domain.NotificationRecord;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataNotificationRepository extends JpaRepository<NotificationRecord, Long> {
}
