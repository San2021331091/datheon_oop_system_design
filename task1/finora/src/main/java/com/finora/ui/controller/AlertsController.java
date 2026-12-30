package com.finora.ui.controller;

import com.finora.domain.AppNotification;
import com.finora.service.NotificationService;
import com.finora.ui.navigation.Workspace;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import static com.finora.ui.controller.Views.*;

/** In-app alerts for money movement, cards, goals, loans and scheduled payments. */
@Component @Scope("prototype")
public class AlertsController {
    @FXML private TableView<AppNotification> table;
    @FXML private Label summary;

    private final NotificationService notifications;
    private final Workspace workspace;

    public AlertsController(NotificationService notifications, Workspace workspace) {
        this.notifications = notifications;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        setup(table, "No alerts yet. Money movement will appear here.");
        var when = column(table, "When", 150, AppNotification::getCreatedAt);
        when.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(java.time.LocalDateTime value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : value.format(TIMESTAMP));
            }
        });
        column(table, "Category", 120, AppNotification::getCategory);
        column(table, "Alert", 220, AppNotification::getTitle);
        column(table, "Details", 460, AppNotification::getMessage);
        column(table, "Status", 90, n -> n.isRead() ? "Read" : "New");
        refresh();
    }

    @FXML private void refresh() {
        workspace.load(() -> new Object[]{notifications.recent(100), notifications.unreadCount()}, data -> {
            @SuppressWarnings("unchecked") var rows = (java.util.List<AppNotification>) data[0];
            long unread = (Long) data[1];
            table.getItems().setAll(rows);
            summary.setText(unread == 0 ? "All caught up." : unread + " unread alert(s).");
        });
    }

    @FXML private void markAllRead() {
        workspace.load(() -> { notifications.markAllRead(); return null; }, ignored -> {
            refresh();
            workspace.success("All alerts marked as read.");
        });
    }
}
