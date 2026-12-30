package com.portfolio.notify.infrastructure.sender;

import com.portfolio.notify.application.port.NotificationConfigurationProvider;
import com.portfolio.notify.domain.NotificationChannel;
import org.springframework.stereotype.Component;

@Component
public class EmailNotificationSender extends AbstractDemoNotificationSender {
    public EmailNotificationSender(NotificationConfigurationProvider configurationProvider) {
        super(configurationProvider, "Email");
    }
    @Override public NotificationChannel getChannel() { return NotificationChannel.EMAIL; }
}
