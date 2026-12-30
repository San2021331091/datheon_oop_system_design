package com.portfolio.notify.application.registry;

import com.portfolio.notify.domain.NotificationChannel;

public class UnsupportedChannelException extends RuntimeException {
    public UnsupportedChannelException(NotificationChannel channel) {
        super("No sender is registered for channel " + channel);
    }
}
