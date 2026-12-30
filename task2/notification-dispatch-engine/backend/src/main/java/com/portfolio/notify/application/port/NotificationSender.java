package com.portfolio.notify.application.port;

import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.NotificationRequest;
import com.portfolio.notify.domain.NotificationResult;

public interface NotificationSender {
    NotificationChannel getChannel();
    NotificationResult send(NotificationRequest request);
}
