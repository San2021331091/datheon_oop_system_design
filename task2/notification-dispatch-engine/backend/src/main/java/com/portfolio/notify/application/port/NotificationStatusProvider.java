package com.portfolio.notify.application.port;

import com.portfolio.notify.domain.NotificationChannel;

public interface NotificationStatusProvider {
    boolean isEnabled(NotificationChannel channel);
}
