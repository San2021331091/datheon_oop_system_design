package com.finora.service;

import com.finora.domain.AppNotification;
import com.finora.repository.NotificationRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    /** Called inside the caller's transaction, so an alert exists only if the money movement committed. */
    public void notify(String title, String message, String category) {
        notifications.save(new AppNotification(title, message, category, LocalDateTime.now(clock)));
    }

    @Transactional(readOnly = true)
    public List<AppNotification> recent(int limit) {
        return notifications.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(0, Math.max(1, Math.min(limit, 200))));
    }

    @Transactional(readOnly = true)
    public long unreadCount() { return notifications.countByReadFlagFalse(); }

    @Transactional
    public void markAllRead() {
        notifications.findByReadFlagFalse().forEach(AppNotification::markRead);
    }
}
