package com.finora.repository;

import com.finora.domain.AppNotification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;
import java.util.List;

public interface NotificationRepository extends Repository<AppNotification, Long> {
    AppNotification save(AppNotification notification);
    List<AppNotification> findAllByOrderByCreatedAtDescIdDesc(Pageable page);
    List<AppNotification> findByReadFlagFalse();
    long countByReadFlagFalse();
    long count();
}
