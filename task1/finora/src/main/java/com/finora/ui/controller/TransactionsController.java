package com.finora.ui.controller;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.service.*;
import com.finora.ui.navigation.Workspace;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

import static com.finora.domain.TransactionType.*;
import static com.finora.ui.controller.Views.*;

@Component @Scope("prototype")
public class TransactionsController {
    @FXML private ComboBox<Account> picker;
    @FXML private ComboBox<TransactionType> type;
    @FXML private TextField amount, description;
    @FXML private Label holder, accountName, policy, balance;
    @FXML private Button submit, history;
    private final AccountService accounts;
    private final TransactionService transactions;
    private final Workspace workspace;

    public TransactionsController(AccountService accounts, TransactionService transactions, Workspace workspace) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        type.getItems().setAll(DEPOSIT, WITHDRAWAL);
        type.setValue(workspace.operation() == null ? DEPOSIT : workspace.operation());
        picker.setOnAction(event -> display());
        refresh();
    }

    @FXML private void refresh() {
        Long id = picker.getValue() == null ? workspace.accountId() : picker.getValue().getId();
        workspace.load(accounts::list, list -> {
            accountPicker(picker, list.stream().filter(a -> a.getStatus() == AccountStatus.ACTIVE).toList(), id, false);
            display();
        });
    }

    private void display() {
        Account selected = picker.getValue();
        submit.setDisable(selected == null);
        history.setDisable(selected == null);
        holder.setText(selected == null ? "No active account available" : selected.getAccountHolderName());
        accountName.setText(selected == null ? "" : selected.type() + "   ·   " + selected.getAccountNumber()
                + "   ·   " + selected.getStatus());
        policy.setText(selected == null ? "" : Views.policy(selected));
        balance.setText(selected == null ? "—" : money(selected.getBalance()));
    }

    @FXML private void review() {
        Account selected = picker.getValue();
        String input = amount.getText().strip();
        if (!input.matches("[0-9]{1,17}(\\.[0-9]{1,2})?")) {
            workspace.error("Enter an amount with up to two decimal places, for example 150.25.");
            return;
        }
        BigDecimal value;
        try {
            value = Money.positive(new BigDecimal(input));
        } catch (BankingException e) {
            workspace.error(e.getMessage());
            return;
        }
        TransactionType operation = type.getValue();
        String note = description.getText().strip();
        if (note.length() > 200) {
            workspace.error("Description exceeds 200 characters.");
            return;
        }
        if (!workspace.confirm("Confirm " + operation, picker.getConverter().toString(selected)
                + "\n" + operation + "   " + money(value) + "\n" + note)) return;

        workspace.load(() -> transactions.submit(selected.getId(), selected.getVersion(), operation, value, note), entry -> {
            amount.clear();
            description.clear();
            refresh();
            workspace.success(operation + " recorded. Updated balance " + money(entry.getBalanceAfter()) + ".");
        });
    }

    @FXML private void history() { workspace.history(picker.getValue().getId()); }
}
