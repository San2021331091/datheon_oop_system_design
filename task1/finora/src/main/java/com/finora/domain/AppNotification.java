package com.finora.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Objects;

/** An in-app alert, like the instant transaction notifications in Monzo / Revolut / Nagad. */
@Entity
@Table(name = "notifications")
public class AppNotification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 120)
    private String title;
    @Column(nullable = false, length = 300)
    private String message;
    @Column(nullable = false, length = 40)
    private String category;
    @Column(name = "is_read", nullable = false)
    private boolean readFlag;
    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected AppNotification() {}

    public AppNotification(String title, String message, String category, LocalDateTime createdAt) {
        this.title = Objects.requireNonNull(title);
        this.message = message.length() > 300 ? message.substring(0, 300) : message;
        this.category = category;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public void markRead() { readFlag = true; }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public String getCategory() { return category; }
    public boolean isRead() { return readFlag; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
