package com.portfolio.notify.presentation.dto;

import com.portfolio.notify.domain.NotificationRecord;
import com.portfolio.notify.domain.NotificationStatus;
import java.time.Instant;

public record NotificationResponse(Long id, String channel, String recipient, String subject, String message,
                                   NotificationStatus status, boolean demo, String detail, Instant createdAt) {
    public static NotificationResponse from(NotificationRecord record) {
        return new NotificationResponse(record.getId(), record.getChannel().name(), record.getRecipient(),
                record.getSubject(), record.getMessage(), record.getStatus(), record.isDemo(),
                record.getDetail(), record.getCreatedAt());
    }
}
