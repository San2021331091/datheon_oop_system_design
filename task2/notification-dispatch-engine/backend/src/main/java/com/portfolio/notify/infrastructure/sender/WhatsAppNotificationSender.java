package com.portfolio.notify.infrastructure.sender;

import com.portfolio.notify.application.port.NotificationConfigurationProvider;
import com.portfolio.notify.domain.NotificationChannel;
import org.springframework.stereotype.Component;

@Component
public class WhatsAppNotificationSender extends AbstractDemoNotificationSender {
    public WhatsAppNotificationSender(NotificationConfigurationProvider configurationProvider) {
        super(configurationProvider, "WhatsApp");
    }
    @Override public NotificationChannel getChannel() { return NotificationChannel.WHATSAPP; }
}
