package com.finora.ui.controller;

import com.finora.domain.*;
import com.finora.service.*;
import com.finora.ui.navigation.Workspace;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.util.HashMap;
import java.util.Map;

import static com.finora.ui.controller.Views.*;

@Component @Scope("prototype")
public class MonthlyController {
    @FXML private ComboBox<Account> picker;
    @FXML private Label policy, summary;
    @FXML private Button preview, process;
    @FXML private TableView<LedgerTransaction> entries;
    private final AccountService accounts;
    private final MonthlyProcessingService service;
    private final Workspace workspace;
    private final Map<Long, String> numbers = new HashMap<>();
    private Account.MonthlyQuote quote;

    public MonthlyController(AccountService accounts, MonthlyProcessingService service, Workspace workspace) {
        this.accounts = accounts;
        this.service = service;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        ledgerTable(entries, numbers, true);
        entries.setPlaceholder(text("Processed entries will appear here.", "muted"));
        picker.setOnAction(event -> reset());
        workspace.load(accounts::list, list -> {
            list.forEach(a -> numbers.put(a.getId(), a.getAccountNumber()));
            accountPicker(picker, list.stream().filter(a -> a.getStatus() == AccountStatus.ACTIVE).toList(), null, false);
            reset();
        });
    }

    private void reset() {
        quote = null;
        process.setDisable(true);
        Account selected = picker.getValue();
        preview.setDisable(selected == null);
        policy.setText(selected == null ? "No active account available" : Views.policy(selected));
        summary.setText("Completed months are posted automatically when you sign in. "
                + "Preview here only to process the current month early.");
        entries.getItems().clear();
    }

    @FXML private void preview() {
        reset();
        long id = picker.getValue().getId();
        workspace.load(() -> service.preview(id), result -> {
            quote = result;
            process.setDisable(false);
            summary.setText(quote.month() + "    •    Interest " + money(quote.interest())
                    + "    •    Fee " + money(quote.fee()) + "    •    Final balance " + money(quote.resultingBalance()));
        });
    }

    @FXML private void process() {
        var confirmed = quote;
        if (!workspace.confirm("Process this account for " + confirmed.month() + "?",
                picker.getConverter().toString(picker.getValue()) + "\n" + summary.getText())) return;
        process.setDisable(true);
        workspace.load(() -> service.process(confirmed), list -> {
            entries.getItems().setAll(list);
            preview.setDisable(true);
            workspace.success(list.isEmpty() ? "Month processed. No interest or fees applied."
                    : "Month processed for " + numbers.get(confirmed.accountId()) + ".");
            entries.setPlaceholder(text("No balance change this month.", "muted"));
        });
    }
}
