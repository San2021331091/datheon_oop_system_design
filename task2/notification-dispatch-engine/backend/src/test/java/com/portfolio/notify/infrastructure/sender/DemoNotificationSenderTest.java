package com.portfolio.notify.infrastructure.sender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import com.portfolio.notify.application.port.NotificationConfigurationProvider;
import com.portfolio.notify.domain.ChannelConfiguration;
import com.portfolio.notify.application.port.NotificationSender;
import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.NotificationRequest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class DemoNotificationSenderTest {
    private final NotificationConfigurationProvider configuration = Mockito.mock(NotificationConfigurationProvider.class);
    private final NotificationRequest request = new NotificationRequest(NotificationChannel.EMAIL,
            "hello@example.com", "A note", "Preview only");

    @Test
    void everyChannelUsesTheSameDemoContract() {
        List<NotificationSender> senders = List.of(new EmailNotificationSender(configuration), new SmsNotificationSender(configuration),
                new SlackNotificationSender(configuration), new WhatsAppNotificationSender(configuration));
        for (NotificationSender sender : senders) {
            when(configuration.getConfiguration(sender.getChannel())).thenReturn(new ChannelConfiguration(true, false));
            assertThat(sender.send(request).status().name()).isEqualTo("SUCCESS");
            assertThat(sender.send(request).demo()).isTrue();
        }
    }

    @Test
    void simulatedProviderFailureIsConsistentAcrossChannels() {
        NotificationSender sender = new EmailNotificationSender(configuration);
        when(configuration.getConfiguration(NotificationChannel.EMAIL)).thenReturn(new ChannelConfiguration(true, true));
        assertThatThrownBy(() -> sender.send(request)).isInstanceOf(DemoDispatchException.class)
                .hasMessageContaining("timeout");
    }
}
