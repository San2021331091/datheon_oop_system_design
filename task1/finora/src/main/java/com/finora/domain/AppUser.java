package com.finora.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;

/**
 * A Finora login user (the admin). Only a BCrypt password hash is stored —
 * the plaintext password never reaches the database, logs or the UI.
 */
@Entity
@Table(name = "app_users")
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 40)
    private String username;
    @Column(name = "username_lower", nullable = false, length = 40, unique = true)
    private String usernameLower;
    @Column(name = "password_hash", nullable = false, length = 72)
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private UserRole role;
    @Column(nullable = false)
    private boolean enabled;
    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;
    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;
    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    @Version
    private long version;

    protected AppUser() {}

    public AppUser(String username, String passwordHash, UserRole role, LocalDateTime createdAt) {
        this.username = Objects.requireNonNull(username).trim();
        this.usernameLower = this.username.toLowerCase(Locale.ROOT);
        this.passwordHash = Objects.requireNonNull(passwordHash);
        this.role = Objects.requireNonNull(role);
        this.enabled = true;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public void recordFailedLogin(LocalDateTime now, int maxAttempts, long lockMinutes) {
        failedAttempts++;
        if (failedAttempts >= maxAttempts) {
            lockedUntil = now.plusMinutes(lockMinutes);
        }
    }

    public void recordSuccessfulLogin(LocalDateTime now) {
        failedAttempts = 0;
        lockedUntil = null;
        lastLoginAt = now;
    }

    /** Enables or disables login. Re-enabling also clears any lockout. */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (enabled) {
            this.failedAttempts = 0;
            this.lockedUntil = null;
        }
    }

    public void changePasswordHash(String newPasswordHash) {
        this.passwordHash = Objects.requireNonNull(newPasswordHash);
        this.failedAttempts = 0;
        this.lockedUntil = null;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public UserRole getRole() { return role; }
    public boolean isEnabled() { return enabled; }
    public int getFailedAttempts() { return failedAttempts; }
    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public LocalDateTime getLastLoginAt() { return lastLoginAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
