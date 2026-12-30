package com.portfolio.notify.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import com.portfolio.notify.application.port.NotificationConfigurationProvider;
import com.portfolio.notify.application.port.NotificationRepository;
import com.portfolio.notify.application.port.NotificationSender;
import com.portfolio.notify.application.registry.NotificationSenderRegistry;
import com.portfolio.notify.domain.ChannelConfiguration;
import com.portfolio.notify.application.service.NotificationService;
import com.portfolio.notify.application.service.NotificationValidator;
import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.NotificationRequest;
import com.portfolio.notify.domain.NotificationResult;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class OpenClosedPrincipleTest {
    @Test
    void addsPushSenderWithoutChangingNotificationService() {
        NotificationSender email = sender(NotificationChannel.EMAIL, "email preview");
        NotificationSender push = sender(NotificationChannel.valueOf("PUSH"), "push preview");
        NotificationRepository repository = Mockito.mock(NotificationRepository.class);
        NotificationConfigurationProvider config = Mockito.mock(NotificationConfigurationProvider.class);
        when(config.getConfiguration(NotificationChannel.valueOf("PUSH"))).thenReturn(new ChannelConfiguration(true, false));
        when(repository.save(Mockito.any())).thenAnswer(call -> call.getArgument(0));
        NotificationService service = new NotificationService(new NotificationSenderRegistry(List.of(email, push)), repository,
                new NotificationValidator(), config);

        var result = service.send(new NotificationRequest(NotificationChannel.valueOf("PUSH"), "device-01", null, "A new alert"));

        assertThat(result.getDetail()).isEqualTo("push preview");
    }

    private NotificationSender sender(NotificationChannel channel, String message) {
        return new NotificationSender() {
            @Override public NotificationChannel getChannel() { return channel; }
            @Override public NotificationResult send(NotificationRequest request) { return NotificationResult.success(message); }
        };
    }
}
