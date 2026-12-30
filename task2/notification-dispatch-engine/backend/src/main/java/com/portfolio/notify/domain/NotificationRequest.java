package com.portfolio.notify.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record NotificationRequest(
        @NotNull NotificationChannel channel,
        @NotBlank @Size(max = 320) String recipient,
        @Size(max = 180) String subject,
        @NotBlank @Size(max = 5000) String message) {
}
