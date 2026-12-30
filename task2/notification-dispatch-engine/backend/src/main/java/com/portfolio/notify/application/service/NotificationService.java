package com.portfolio.notify.application.service;

import com.portfolio.notify.application.port.NotificationConfigurationProvider;
import com.portfolio.notify.application.port.NotificationRepository;
import com.portfolio.notify.application.registry.NotificationSenderRegistry;
import com.portfolio.notify.domain.NotificationRecord;
import com.portfolio.notify.domain.NotificationRequest;
import com.portfolio.notify.domain.NotificationResult;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private final NotificationSenderRegistry registry;
    private final NotificationRepository repository;
    private final NotificationValidator validator;
    private final NotificationConfigurationProvider configurationProvider;

    public NotificationService(NotificationSenderRegistry registry, NotificationRepository repository,
                               NotificationValidator validator,
                               NotificationConfigurationProvider configurationProvider) {
        this.registry = registry;
        this.repository = repository;
        this.validator = validator;
        this.configurationProvider = configurationProvider;
    }

    public NotificationRecord send(NotificationRequest request) {
        validator.validate(request);
        if (!configurationProvider.getConfiguration(request.channel()).enabled()) {
            throw new ChannelDisabledException(request.channel());
        }

        NotificationResult result;
        try {
            result = registry.getSender(request.channel()).send(request);
        } catch (RuntimeException exception) {
            log.warn("Demo sender failed for {}: {}", request.channel(), exception.getMessage());
            result = NotificationResult.failed("Dispatch failed: " + safeMessage(exception));
        }
        NotificationRecord record = new NotificationRecord(request.channel(), request.recipient(), request.subject(),
                request.message(), result.status(), result.demo(), result.message(), Instant.now());
        NotificationRecord saved = repository.save(record);
        log.info("Notification {} recorded for channel {} with status {} (demo={})",
                saved.getId(), saved.getChannel(), saved.getStatus(), saved.isDemo());
        return saved;
    }

    private String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? "The demo sender encountered an error." : message;
    }
}
