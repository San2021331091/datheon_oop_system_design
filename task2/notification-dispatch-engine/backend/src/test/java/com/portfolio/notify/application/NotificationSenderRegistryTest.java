package com.portfolio.notify.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.portfolio.notify.application.port.NotificationSender;
import com.portfolio.notify.application.registry.NotificationSenderRegistry;
import com.portfolio.notify.application.registry.UnsupportedChannelException;
import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.NotificationRequest;
import com.portfolio.notify.domain.NotificationResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class NotificationSenderRegistryTest {
    @Test
    void resolvesSendersByTheirDeclaredChannel() {
        NotificationSender email = sender(NotificationChannel.EMAIL);
        NotificationSender slack = sender(NotificationChannel.SLACK);
        NotificationSenderRegistry registry = new NotificationSenderRegistry(List.of(email, slack));

        assertThat(registry.getSender(NotificationChannel.EMAIL)).isSameAs(email);
        assertThat(registry.channels()).containsExactly(NotificationChannel.EMAIL, NotificationChannel.SLACK);
    }

    @Test
    void reportsMissingChannelClearly() {
        NotificationSenderRegistry registry = new NotificationSenderRegistry(List.of(sender(NotificationChannel.EMAIL)));
        assertThatThrownBy(() -> registry.getSender(NotificationChannel.WHATSAPP))
                .isInstanceOf(UnsupportedChannelException.class)
                .hasMessageContaining("WHATSAPP");
    }

    private NotificationSender sender(NotificationChannel channel) {
        return new NotificationSender() {
            @Override public NotificationChannel getChannel() { return channel; }
            @Override public NotificationResult send(NotificationRequest request) { return NotificationResult.success("ready"); }
        };
    }
}
