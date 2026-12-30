package com.portfolio.notify.application.service;

import com.portfolio.notify.domain.NotificationChannel;

public class ChannelDisabledException extends RuntimeException {
    public ChannelDisabledException(NotificationChannel channel) {
        super(channel + " is currently disabled.");
    }
}
