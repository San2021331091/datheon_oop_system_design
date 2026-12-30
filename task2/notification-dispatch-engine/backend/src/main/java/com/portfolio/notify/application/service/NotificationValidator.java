package com.portfolio.notify.application.service;

import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.NotificationRequest;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class NotificationValidator {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9][0-9 ()-]{6,20}$");

    public void validate(NotificationRequest request) {
        if (request == null) throw new InvalidNotificationException("Notification request is required.");
        if (request.channel() == null) throw new InvalidNotificationException("Choose a notification channel.");
        if (request.recipient() == null || request.recipient().isBlank()) {
            throw new InvalidNotificationException("A recipient is required.");
        }
        if (request.message() == null || request.message().isBlank()) {
            throw new InvalidNotificationException("A message is required.");
        }
        if (request.channel() == NotificationChannel.EMAIL && !EMAIL.matcher(request.recipient()).matches()) {
            throw new InvalidNotificationException("Enter a valid email address for Email.");
        }
        if ((request.channel() == NotificationChannel.SMS || request.channel() == NotificationChannel.WHATSAPP)
                && !PHONE.matcher(request.recipient()).matches()) {
            throw new InvalidNotificationException("Enter a valid phone number for this channel.");
        }
        if (request.channel() == NotificationChannel.SLACK && request.recipient().isBlank()) {
            throw new InvalidNotificationException("Enter a Slack channel or recipient.");
        }
        if (request.channel() == NotificationChannel.EMAIL && (request.subject() == null || request.subject().isBlank())) {
            throw new InvalidNotificationException("Email notifications need a subject.");
        }
    }
}
