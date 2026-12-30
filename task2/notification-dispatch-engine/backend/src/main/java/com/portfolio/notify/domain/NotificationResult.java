package com.portfolio.notify.domain;

public record NotificationResult(NotificationStatus status, String message, boolean demo) {
    public static NotificationResult success(String message) {
        return new NotificationResult(NotificationStatus.SUCCESS, message, true);
    }

    public static NotificationResult failed(String message) {
        return new NotificationResult(NotificationStatus.FAILED, message, true);
    }
}
