package com.portfolio.notify.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.portfolio.notify.application.port.NotificationConfigurationProvider;
import com.portfolio.notify.application.port.NotificationRepository;
import com.portfolio.notify.application.port.NotificationSender;
import com.portfolio.notify.application.registry.NotificationSenderRegistry;
import com.portfolio.notify.domain.ChannelConfiguration;
import com.portfolio.notify.application.service.ChannelDisabledException;
import com.portfolio.notify.application.service.NotificationService;
import com.portfolio.notify.application.service.NotificationValidator;
import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.NotificationRecord;
import com.portfolio.notify.domain.NotificationRequest;
import com.portfolio.notify.domain.NotificationResult;
import com.portfolio.notify.domain.NotificationStatus;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class NotificationServiceTest {
    private final NotificationRepository repository = Mockito.mock(NotificationRepository.class);
    private final NotificationConfigurationProvider configuration = Mockito.mock(NotificationConfigurationProvider.class);

    @Test
    void dispatchesThroughRegistryAndPersistsDemoResult() {
        NotificationSender sender = sender(NotificationChannel.EMAIL, NotificationResult.success("preview ready"));
        NotificationService service = new NotificationService(new NotificationSenderRegistry(List.of(sender)), repository,
                new NotificationValidator(), configuration);
        when(configuration.getConfiguration(NotificationChannel.EMAIL)).thenReturn(new ChannelConfiguration(true, false));
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));

        NotificationRecord record = service.send(new NotificationRequest(NotificationChannel.EMAIL,
                "hello@example.com", "Welcome", "Hello"));

        assertThat(record.getStatus()).isEqualTo(NotificationStatus.SUCCESS);
        assertThat(record.getDetail()).isEqualTo("preview ready");
        assertThat(record.isDemo()).isTrue();
        verify(repository).save(any(NotificationRecord.class));
    }

    @Test
    void convertsSenderExceptionsIntoPersistedFailureHistory() {
        NotificationSender sender = new NotificationSender() {
            @Override public NotificationChannel getChannel() { return NotificationChannel.EMAIL; }
            @Override public NotificationResult send(NotificationRequest request) { throw new IllegalStateException("provider timeout"); }
        };
        NotificationService service = new NotificationService(new NotificationSenderRegistry(List.of(sender)), repository,
                new NotificationValidator(), configuration);
        when(configuration.getConfiguration(NotificationChannel.EMAIL)).thenReturn(new ChannelConfiguration(true, false));
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));

        NotificationRecord record = service.send(new NotificationRequest(NotificationChannel.EMAIL,
                "hello@example.com", "Welcome", "Hello"));

        assertThat(record.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(record.getDetail()).contains("provider timeout");
    }

    @Test
    void disabledChannelDoesNotCallSender() {
        NotificationSender sender = sender(NotificationChannel.EMAIL, NotificationResult.success("ready"));
        NotificationService service = new NotificationService(new NotificationSenderRegistry(List.of(sender)), repository,
                new NotificationValidator(), configuration);
        when(configuration.getConfiguration(NotificationChannel.EMAIL)).thenReturn(new ChannelConfiguration(false, false));

        assertThatThrownBy(() -> service.send(new NotificationRequest(NotificationChannel.EMAIL,
                "hello@example.com", "Welcome", "Hello"))).isInstanceOf(ChannelDisabledException.class);
        verify(repository, never()).save(any());
    }

    private NotificationSender sender(NotificationChannel channel, NotificationResult result) {
        return new NotificationSender() {
            @Override public NotificationChannel getChannel() { return channel; }
            @Override public NotificationResult send(NotificationRequest request) { return result; }
        };
    }
}
