package com.finora.ui.controller;

import com.finora.config.Policies;
import com.finora.domain.AccountType;
import com.finora.service.AdminSession;
import com.finora.service.AuthService;
import com.finora.service.AuthService.AdminSummary;
import com.finora.service.DataResetService;
import com.finora.service.DatabaseStatusService;
import com.finora.ui.navigation.Workspace;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.List;

@Component @Scope("prototype")
public class SettingsController {
    @FXML private Label status, adminName;
    @FXML private VBox policies;
    @FXML private PasswordField currentPassword, newPassword, confirmPassword;
    @FXML private TableView<AdminSummary> admins;
    @FXML private TextField newAdminUsername;
    @FXML private PasswordField newAdminPassword, newAdminConfirm;
    @FXML private PasswordField resetPassword, resetConfirm;
    @FXML private Button toggleAdmin, deleteAdmin, resetAdminPassword;
    @FXML private Button changePasswordButton, addAdminButton;
    @FXML private VBox changeChecklistBox, addChecklistBox, resetChecklistBox;
    private final PasswordChecklist changeChecklist = new PasswordChecklist();
    private final PasswordChecklist addChecklist = new PasswordChecklist();
    private final PasswordChecklist resetChecklist = new PasswordChecklist();
    private final Workspace workspace;
    private final DatabaseStatusService database;
    private final Policies config;
    private final AuthService auth;
    private final AdminSession session;
    private final DataResetService dataReset;

    public SettingsController(Workspace workspace, DatabaseStatusService database, Policies config,
                              AuthService auth, AdminSession session, DataResetService dataReset) {
        this.workspace = workspace;
        this.database = database;
        this.config = config;
        this.auth = auth;
        this.session = session;
        this.dataReset = dataReset;
    }

    @FXML private void initialize() {
        for (var type : AccountType.values()) {
            var sample = config.open(type, "Demo", "Demo", LocalDateTime.MIN);
            policies.getChildren().add(new Label(type + "    •    " + Views.policy(sample)));
        }
        adminName.setText(session.currentUsername() != null ? session.currentUsername() : "Admin");
        Views.setup(admins, "No admin users");
        Views.column(admins, "Username", 180, AdminSummary::username);
        Views.column(admins, "Role", 110, summary -> summary.role().name());
        Views.column(admins, "Status", 120, AdminSummary::status);
        Views.column(admins, "Created", 150,
                summary -> summary.createdAt() == null ? "" : summary.createdAt().format(Views.TIMESTAMP));
        Views.column(admins, "Last login", 150,
                summary -> summary.lastLoginAt() == null ? "Never"
                        : summary.lastLoginAt().format(Views.TIMESTAMP));
        admins.getColumns().forEach(column -> column.setSortable(false));
        admins.getSelectionModel().selectedItemProperty()
                .addListener((observable, previous, selected) -> updateAdminButtons());
        changeChecklistBox.getChildren().add(changeChecklist);
        addChecklistBox.getChildren().add(addChecklist);
        resetChecklistBox.getChildren().add(resetChecklist);
        currentPassword.textProperty().addListener((o, a, b) -> updatePasswordForms());
        newPassword.textProperty().addListener((o, a, b) -> updatePasswordForms());
        confirmPassword.textProperty().addListener((o, a, b) -> updatePasswordForms());
        newAdminUsername.textProperty().addListener((o, a, b) -> updatePasswordForms());
        newAdminPassword.textProperty().addListener((o, a, b) -> updatePasswordForms());
        newAdminConfirm.textProperty().addListener((o, a, b) -> updatePasswordForms());
        resetPassword.textProperty().addListener((o, a, b) -> updatePasswordForms());
        resetConfirm.textProperty().addListener((o, a, b) -> updatePasswordForms());
        updateAdminButtons();
        updatePasswordForms();
        // One background load for both: Workspace runs a single task at a time.
        String actor = session.currentUsername();
        workspace.load(() -> new SettingsData(database.serverVersion(), auth.listAdmins(actor)),
                data -> {
                    showStatus(data.version());
                    showAdmins(data.admins());
                });
    }

    private record SettingsData(String version, List<AdminSummary> admins) {}

    @FXML private void changePassword() {
        String username = session.currentUsername();
        String current = currentPassword.getText();
        String next = newPassword.getText();
        String repeated = confirmPassword.getText();
        workspace.load(() -> {
            auth.changePassword(username, current, next, repeated);
            return true;
        }, done -> {
            currentPassword.clear();
            newPassword.clear();
            confirmPassword.clear();
            workspace.success("Password changed. Use the new password next time you log in.");
        });
    }

    @FXML private void addAdmin() {
        String actor = session.currentUsername();
        String username = newAdminUsername.getText();
        String password = newAdminPassword.getText();
        String confirm = newAdminConfirm.getText();
        workspace.load(() -> auth.addAdmin(actor, username, password, confirm), added -> {
            newAdminUsername.clear();
            newAdminPassword.clear();
            newAdminConfirm.clear();
            workspace.success("Admin " + added.username() + " added. They can log in now.");
            refreshAdmins();
        });
    }

    @FXML private void toggleAdmin() {
        AdminSummary selected = admins.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        String actor = session.currentUsername();
        boolean enable = !selected.enabled();
        String verb = enable ? "Enable" : "Disable";
        if (!workspace.confirm(verb + " admin " + selected.username() + "?",
                enable ? "This admin will be able to log in again."
                        : "This admin will not be able to log in until re-enabled.")) return;
        workspace.load(() -> {
            auth.setAdminEnabled(actor, selected.username(), enable);
            return true;
        }, done -> {
            workspace.success("Admin " + selected.username() + (enable ? " enabled." : " disabled."));
            refreshAdmins();
        });
    }

    @FXML private void deleteAdmin() {
        AdminSummary selected = admins.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        String actor = session.currentUsername();
        if (!workspace.confirm("Delete admin " + selected.username() + "?",
                "This permanently removes the admin account. Banking data is not affected.")) return;
        workspace.load(() -> {
            auth.deleteAdmin(actor, selected.username());
            return true;
        }, done -> {
            workspace.success("Admin " + selected.username() + " deleted.");
            refreshAdmins();
        });
    }

    @FXML private void resetAdminPassword() {
        AdminSummary selected = admins.getSelectionModel().getSelectedItem();
        if (selected == null) {
            workspace.error("Select an admin in the table first.");
            return;
        }
        String actor = session.currentUsername();
        String password = resetPassword.getText();
        String confirm = resetConfirm.getText();
        if (!workspace.confirm("Reset password for " + selected.username() + "?",
                "Their old password will stop working immediately.")) return;
        workspace.load(() -> {
            auth.resetAdminPassword(actor, selected.username(), password, confirm);
            return true;
        }, done -> {
            resetPassword.clear();
            resetConfirm.clear();
            workspace.success("Password reset for " + selected.username()
                    + ". Share the new password with them securely.");
            refreshAdmins();
        });
    }

    private void refreshAdmins() {
        String actor = session.currentUsername();
        workspace.load(() -> auth.listAdmins(actor), this::showAdmins);
    }

    private void showAdmins(List<AdminSummary> list) {
        String selected = admins.getSelectionModel().getSelectedItem() == null
                ? null : admins.getSelectionModel().getSelectedItem().username();
        admins.getItems().setAll(list);
        list.stream()
                .filter(summary -> summary.username().equals(selected))
                .findFirst()
                .ifPresent(summary -> admins.getSelectionModel().select(summary));
        updateAdminButtons();
    }

    private void updateAdminButtons() {
        AdminSummary selected = admins.getSelectionModel().getSelectedItem();
        boolean self = selected != null
                && selected.username().equalsIgnoreCase(session.currentUsername());
        toggleAdmin.setDisable(selected == null || self);
        toggleAdmin.setText(selected != null && !selected.enabled() ? "Enable" : "Disable");
        deleteAdmin.setDisable(selected == null || self);
        updatePasswordForms();
    }

    /** Live policy checklists; submit stays disabled until every rule passes. */
    private void updatePasswordForms() {
        boolean changeOk = changeChecklist.update(session.currentUsername(),
                newPassword.getText(), confirmPassword.getText());
        changePasswordButton.setDisable(!changeOk
                || currentPassword.getText() == null || currentPassword.getText().isEmpty());
        boolean addOk = addChecklist.update(newAdminUsername.getText(),
                newAdminPassword.getText(), newAdminConfirm.getText());
        addAdminButton.setDisable(!addOk
                || newAdminUsername.getText() == null || newAdminUsername.getText().isBlank());
        AdminSummary selected = admins.getSelectionModel().getSelectedItem();
        boolean self = selected != null
                && selected.username().equalsIgnoreCase(session.currentUsername());
        boolean resetOk = resetChecklist.update(
                selected == null ? "" : selected.username(),
                resetPassword.getText(), resetConfirm.getText());
        resetAdminPassword.setDisable(selected == null || self || !resetOk);
    }

    @FXML private void removeDemoData() {
        var dialog = new TextInputDialog();
        dialog.setTitle("Finora · Remove Demo Data");
        dialog.setHeaderText("Delete ALL banking data?");
        dialog.setContentText("Accounts, ledger history, cards, goals, loans, scheduled "
                + "payments, beneficiaries and alerts will be permanently deleted. "
                + "Admin users are kept. Type DELETE to confirm:");
        String typed = dialog.showAndWait().orElse("");
        if (!DataResetService.CONFIRMATION.equals(typed.trim())) {
            if (!typed.isBlank()) workspace.error("Confirmation did not match DELETE. Nothing was deleted.");
            return;
        }
        if (!workspace.confirm("Remove all banking data?",
                "This permanently deletes every account and transaction. "
                        + "Admin logins are kept. This cannot be undone.")) return;
        String actor = session.currentUsername();
        workspace.load(() -> dataReset.removeAllBankingData(actor, typed), result -> {
            workspace.show(com.finora.ui.navigation.Page.DASHBOARD);
            workspace.success("Demo data removed: " + result.total() + " records deleted ("
                    + result.accounts() + " accounts, " + result.ledgerEntries()
                    + " ledger entries). Admin users kept.");
        });
    }

    @FXML private void check() {
        workspace.load(database::serverVersion, this::showStatus);
    }

    private void showStatus(String version) {
        status.setText(version == null ? "Disconnected"
                : "Connected   •   Secure connection");
    }
}
