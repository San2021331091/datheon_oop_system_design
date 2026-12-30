package com.finora.service;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import org.springframework.stereotype.Component;

/**
 * In-memory session for the signed-in admin. Nothing is persisted: closing
 * Finora always requires logging in again.
 */
@Component
public class AdminSession {
    private final ObjectProperty<String> username = new SimpleObjectProperty<>();
    private Runnable logoutHandler;

    public ObjectProperty<String> username() { return username; }
    public String currentUsername() { return username.get(); }
    public boolean isSignedIn() { return username.get() != null; }

    public void signIn(String adminUsername) {
        username.set(adminUsername);
    }

    /** Registered by the desktop shell so Logout can return to the login screen. */
    public void setLogoutHandler(Runnable handler) {
        this.logoutHandler = handler;
    }

    public void signOut() {
        username.set(null);
        if (logoutHandler != null) logoutHandler.run();
    }
}
