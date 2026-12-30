package com.finora.ui.controller;

import com.finora.domain.*;
import com.finora.service.*;
import com.finora.ui.navigation.Workspace;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.finora.ui.controller.Views.*;

/** Savings goals / DPS-style pots with progress tracking. */
@Component @Scope("prototype")
public class GoalsController {
    @FXML private ComboBox<Account> goalAccount;
    @FXML private TextField name, target, moveAmount;
    @FXML private DatePicker targetDate;
    @FXML private TableView<SavingsGoal> table;
    @FXML private Label goalSelectedLabel;
    @FXML private ProgressBar progress;
    @FXML private Button contributeButton, withdrawButton, cancelButton;

    private final AccountService accounts;
    private final GoalService goals;
    private final Workspace workspace;
    private final Map<Long, String> accountNames = new HashMap<>();

    public GoalsController(AccountService accounts, GoalService goals, Workspace workspace) {
        this.accounts = accounts;
        this.goals = goals;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        setup(table, "No savings goals yet");
        column(table, "Goal", 200, SavingsGoal::getName);
        column(table, "Account", 120, g -> accountNames.getOrDefault(g.getAccountId(), ""));
        monetary(table, "Saved (৳)", 130, SavingsGoal::getSavedAmount, false);
        monetary(table, "Target (৳)", 130, SavingsGoal::getTargetAmount, false);
        column(table, "Progress", 95, g -> g.progressPercent() + "%");
        column(table, "Target date", 115, g -> g.getTargetDate() == null ? "" : g.getTargetDate().toString());
        column(table, "Status", 105, SavingsGoal::getStatus);
        table.getSelectionModel().selectedItemProperty().addListener((o, old, value) -> describe(value));
        refresh();
    }

    private SavingsGoal current() { return table.getSelectionModel().getSelectedItem(); }

    private void describe(SavingsGoal goal) {
        goalSelectedLabel.setText(goal == null ? "Select a goal"
                : goal.getName() + "   ·   " + money(goal.getSavedAmount()) + " of "
                + money(goal.getTargetAmount()) + "   ·   " + goal.progressPercent() + "%");
        progress.setProgress(goal == null ? 0 : goal.progressPercent() / 100.0);
        boolean active = goal != null && goal.getStatus() == GoalStatus.ACTIVE;
        boolean hasMoney = goal != null && goal.getSavedAmount().signum() > 0;
        contributeButton.setDisable(!active);
        withdrawButton.setDisable(goal == null || goal.getStatus() == GoalStatus.CANCELLED || !hasMoney);
        cancelButton.setDisable(!active || hasMoney);
    }

    private Long pendingSelectId;

    @FXML private void refresh() {
        Long keepId = pendingSelectId != null ? pendingSelectId
                : current() == null ? null : current().getId();
        pendingSelectId = null;
        workspace.load(() -> new Object[]{accounts.list(), goals.list()}, data -> {
            @SuppressWarnings("unchecked") var list = (List<Account>) data[0];
            @SuppressWarnings("unchecked") var rows = (List<SavingsGoal>) data[1];
            list.forEach(a -> accountNames.put(a.getId(), a.getAccountNumber()));
            accountPicker(goalAccount, list.stream().filter(a -> a.getStatus() == AccountStatus.ACTIVE).toList(), null, false);
            table.getItems().setAll(rows);
            rows.stream().filter(g -> g.getId().equals(keepId)).findFirst()
                    .ifPresentOrElse(g -> table.getSelectionModel().select(g),
                            () -> table.getSelectionModel().selectFirst());
            describe(current());
        });
    }

    @FXML private void create() {
        Account selected = goalAccount.getValue();
        if (selected == null) { workspace.error("Create or unfreeze an active account first."); return; }
        BigDecimal value = parseAmount(target.getText(), workspace);
        if (value == null) return;
        String goalName = name.getText();
        workspace.load(() -> goals.create(selected.getId(), goalName, value, targetDate.getValue()), goal -> {
            name.clear();
            target.clear();
            pendingSelectId = goal.getId();
            refresh();
            workspace.success("Goal created: " + goal.getName() + ", target " + money(goal.getTargetAmount()) + ".");
        });
    }

    @FXML private void contribute() {
        SavingsGoal goal = current();
        if (goal == null) { workspace.error("Select a goal first."); return; }
        BigDecimal value = parseAmount(moveAmount.getText(), workspace);
        if (value == null) return;
        if (!workspace.confirm("Add to goal", money(value) + " from the linked account into " + goal.getName())) return;
        workspace.load(() -> goals.contribute(goal.getId(), value), entry -> {
            moveAmount.clear();
            refresh();
            workspace.success("Added to goal. Account balance " + money(entry.getBalanceAfter()) + ".");
        });
    }

    @FXML private void withdraw() {
        SavingsGoal goal = current();
        if (goal == null) { workspace.error("Select a goal first."); return; }
        BigDecimal value = parseAmount(moveAmount.getText(), workspace);
        if (value == null) return;
        if (!workspace.confirm("Withdraw from goal", money(value) + " from " + goal.getName() + " back to the linked account")) return;
        workspace.load(() -> goals.withdraw(goal.getId(), value), entry -> {
            moveAmount.clear();
            refresh();
            workspace.success("Returned to account. Balance " + money(entry.getBalanceAfter()) + ".");
        });
    }

    @FXML private void cancel() {
        SavingsGoal goal = current();
        if (goal == null) { workspace.error("Select a goal first."); return; }
        if (!workspace.confirm("Cancel goal", goal.getName() + "\nSaved money must be withdrawn first.")) return;
        workspace.load(() -> { goals.cancel(goal.getId()); return null; }, ignored -> {
            refresh();
            workspace.success("Goal cancelled.");
        });
    }
}
