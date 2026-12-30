package com.portfolio.notify.infrastructure.sender;

import com.portfolio.notify.application.port.NotificationConfigurationProvider;
import com.portfolio.notify.domain.NotificationChannel;
import org.springframework.stereotype.Component;

@Component
public class SmsNotificationSender extends AbstractDemoNotificationSender {
    public SmsNotificationSender(NotificationConfigurationProvider configurationProvider) {
        super(configurationProvider, "SMS");
    }
    @Override public NotificationChannel getChannel() { return NotificationChannel.SMS; }
}
