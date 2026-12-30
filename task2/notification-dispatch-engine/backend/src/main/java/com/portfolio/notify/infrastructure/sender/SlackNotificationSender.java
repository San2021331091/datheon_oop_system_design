package com.portfolio.notify.infrastructure.sender;

import com.portfolio.notify.application.port.NotificationConfigurationProvider;
import com.portfolio.notify.domain.NotificationChannel;
import org.springframework.stereotype.Component;

@Component
public class SlackNotificationSender extends AbstractDemoNotificationSender {
    public SlackNotificationSender(NotificationConfigurationProvider configurationProvider) {
        super(configurationProvider, "Slack");
    }
    @Override public NotificationChannel getChannel() { return NotificationChannel.SLACK; }
}
