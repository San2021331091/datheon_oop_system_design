package com.portfolio.notify.application.service;

import com.portfolio.notify.application.port.NotificationRepository;
import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.NotificationRecord;
import com.portfolio.notify.domain.NotificationStatus;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class NotificationHistoryService {
    private final NotificationRepository repository;

    public NotificationHistoryService(NotificationRepository repository) { this.repository = repository; }

    public List<NotificationRecord> search(String query, NotificationChannel channel, NotificationStatus status) {
        String normalized = query == null ? "" : query.trim().toLowerCase();
        return repository.findAll().stream()
                .filter(record -> channel == null || record.getChannel() == channel)
                .filter(record -> status == null || record.getStatus() == status)
                .filter(record -> normalized.isBlank()
                        || record.getRecipient().toLowerCase().contains(normalized)
                        || record.getMessage().toLowerCase().contains(normalized)
                        || String.valueOf(record.getId()).contains(normalized))
                .sorted(Comparator.comparing(NotificationRecord::getCreatedAt).reversed())
                .toList();
    }

    public Optional<NotificationRecord> get(Long id) { return repository.findById(id); }
    public long count() { return repository.count(); }
}
