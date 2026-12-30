package com.portfolio.notify.infrastructure.sender;

import com.portfolio.notify.application.port.NotificationConfigurationProvider;
import com.portfolio.notify.application.port.NotificationSender;
import com.portfolio.notify.domain.ChannelConfiguration;
import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.NotificationRequest;
import com.portfolio.notify.domain.NotificationResult;

abstract class AbstractDemoNotificationSender implements NotificationSender {
    private final NotificationConfigurationProvider configurationProvider;
    private final String channelName;

    AbstractDemoNotificationSender(NotificationConfigurationProvider configurationProvider, String channelName) {
        this.configurationProvider = configurationProvider;
        this.channelName = channelName;
    }

    @Override
    public NotificationResult send(NotificationRequest request) {
        ChannelConfiguration configuration = configurationProvider.getConfiguration(getChannel());
        if (configuration.simulateFailure()) {
            throw new DemoDispatchException("Simulated " + channelName + " provider timeout.");
        }
        return NotificationResult.success("Demo dispatch prepared for " + channelName + ". No external message was delivered.");
    }
}
