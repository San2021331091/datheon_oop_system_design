package com.portfolio.notify.application.registry;

import com.portfolio.notify.application.port.NotificationSender;
import com.portfolio.notify.domain.NotificationChannel;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class NotificationSenderRegistry {
    private final Map<NotificationChannel, NotificationSender> senders;

    public NotificationSenderRegistry(List<NotificationSender> senderList) {
        this.senders = senderList.stream().collect(Collectors.toUnmodifiableMap(
                NotificationSender::getChannel, Function.identity()));
    }

    public NotificationSender getSender(NotificationChannel channel) {
        NotificationSender sender = senders.get(channel);
        if (sender == null) throw new UnsupportedChannelException(channel);
        return sender;
    }

    public List<NotificationChannel> channels() {
        return senders.keySet().stream().sorted().toList();
    }
}
