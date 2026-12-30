package com.portfolio.notify.infrastructure.persistence;

import com.portfolio.notify.application.port.NotificationRepository;
import com.portfolio.notify.domain.NotificationRecord;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaNotificationRepository implements NotificationRepository {
    private final SpringDataNotificationRepository repository;

    public JpaNotificationRepository(SpringDataNotificationRepository repository) { this.repository = repository; }
    @Override public NotificationRecord save(NotificationRecord record) { return repository.save(record); }
    @Override public List<NotificationRecord> findAll() { return repository.findAll(); }
    @Override public Optional<NotificationRecord> findById(Long id) { return repository.findById(id); }
    @Override public long count() { return repository.count(); }
}
