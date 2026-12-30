package com.portfolio.notify.application.port;

import com.portfolio.notify.domain.NotificationRecord;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository {
    NotificationRecord save(NotificationRecord record);
    List<NotificationRecord> findAll();
    Optional<NotificationRecord> findById(Long id);
    long count();
}
