package com.finora.ui.controller;

import com.finora.service.PasswordPolicy;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import java.util.List;

/**
 * Live password-policy checklist shown under every "set password" form.
 * Updates as the admin types; the form's submit button stays disabled
 * until {@link #update} reports every rule passing. The same
 * {@link PasswordPolicy} is enforced again in AuthService.
 */
final class PasswordChecklist extends VBox {
    private final List<Label> rows;

    PasswordChecklist() {
        setSpacing(2);
        rows = PasswordPolicy.evaluate("", "", "").stream()
                .map(check -> {
                    Label label = new Label();
                    label.getStyleClass().add("password-check");
                    return label;
                })
                .toList();
        getChildren().addAll(rows);
        update("", "", "");
    }

    /** Refreshes the checklist; returns true when the password may be submitted. */
    boolean update(String username, String password, String confirm) {
        List<PasswordPolicy.Check> checks = PasswordPolicy.evaluate(username, password, confirm);
        for (int i = 0; i < checks.size(); i++) {
            PasswordPolicy.Check check = checks.get(i);
            Label row = rows.get(i);
            row.setText((check.passed() ? "✓  " : "○  ") + check.label());
            row.getStyleClass().setAll("label", "password-check",
                    check.passed() ? "passed" : "pending");
        }
        return PasswordPolicy.isValid(username, password, confirm);
    }
}
