package com.portfolio.notify.presentation.controller;

public class NotificationNotFoundException extends RuntimeException {
    public NotificationNotFoundException(Long id) { super("Notification " + id + " was not found."); }
}
