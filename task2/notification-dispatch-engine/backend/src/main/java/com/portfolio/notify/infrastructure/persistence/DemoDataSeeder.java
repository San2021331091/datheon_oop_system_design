package com.portfolio.notify.infrastructure.persistence;

import com.portfolio.notify.application.port.NotificationRepository;
import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.NotificationRecord;
import com.portfolio.notify.domain.NotificationStatus;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
public class DemoDataSeeder implements CommandLineRunner {
    private final NotificationRepository repository;

    public DemoDataSeeder(NotificationRepository repository) { this.repository = repository; }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) return;
        List<NotificationRecord> records = new ArrayList<>(1248);
        Instant now = Instant.now();
        for (int index = 0; index < 1248; index++) {
            int bucket = index % 100;
            NotificationChannel channel = bucket < 35 ? NotificationChannel.EMAIL
                    : bucket < 65 ? NotificationChannel.SMS
                    : bucket < 85 ? NotificationChannel.SLACK : NotificationChannel.WHATSAPP;
            boolean failed = index < 38;
            Instant createdAt = now.minus(ThreadLocalRandom.current().nextLong(7 * 24 * 60), ChronoUnit.MINUTES);
            String recipient = switch (channel) {
                case EMAIL -> "member." + (index + 1) + "@example.com";
                case SMS, WHATSAPP -> "+1 555 01" + String.format("%03d", index % 1000);
                case SLACK -> "#product-updates";
                case PUSH -> "device-" + index;
            };
            String subject = channel == NotificationChannel.EMAIL ? "Your weekly product update" : null;
            String message = failed ? "Delivery window expired; the demo provider timed out."
                    : "Your scheduled update is ready. This is sample delivery history.";
            records.add(new NotificationRecord(channel, recipient, subject, message,
                    failed ? NotificationStatus.FAILED : NotificationStatus.SUCCESS, true,
                    failed ? "Demo provider timeout" : "Demo dispatch prepared. No external message was delivered.", createdAt));
        }
        records.forEach(repository::save);
    }
}
