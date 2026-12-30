package com.portfolio.notify.application.port;

import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.ChannelConfiguration;

public interface NotificationConfigurationProvider {
    ChannelConfiguration getConfiguration(NotificationChannel channel);
    ChannelConfiguration update(NotificationChannel channel, ChannelConfiguration configuration);
}
