package com.finora.ui.controller;

import com.finora.domain.*;
import com.finora.service.*;
import com.finora.ui.navigation.Workspace;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static com.finora.ui.controller.Views.*;

@Component @Scope("prototype")
public class LedgerController {
    @FXML private ComboBox<Account> picker;
    @FXML private ComboBox<TransactionType> type;
    @FXML private DatePicker from, to;
    @FXML private TableView<LedgerTransaction> ledger;
    @FXML private Label count;
    @FXML private Button previous, next;
    private final AccountService accounts;
    private final LedgerService service;
    private final Workspace workspace;
    private final Map<Long, String> numbers = new HashMap<>();
    private int page;
    private record Filter(Long account, TransactionType type, LocalDate from, LocalDate through) {}
    private Filter applied;

    public LedgerController(AccountService accounts, LedgerService service, Workspace workspace) {
        this.accounts = accounts;
        this.service = service;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        type.getItems().setAll(TransactionType.values());
        previous.setDisable(true);
        next.setDisable(true);
        ledgerTable(ledger, numbers, true);
        workspace.load(accounts::list, list -> {
            list.forEach(a -> numbers.put(a.getId(), a.getAccountNumber()));
            accountPicker(picker, list, workspace.accountId(), true);
            apply();
        });
    }

    @FXML private void reset() {
        picker.setValue(null);
        type.setValue(null);
        from.setValue(null);
        to.setValue(null);
        apply();
    }

    @FXML private void apply() {
        Long id = picker.getValue() == null ? null : picker.getValue().getId();
        load(new Filter(id, type.getValue(), from.getValue(), to.getValue()), 0);
    }

    private void load(Filter filter, int index) {
        workspace.load(() -> service.history(filter.account, filter.type, filter.from, filter.through, index, 20), result -> {
            applied = filter;
            page = index;
            ledger.getItems().setAll(result.getContent());
            ledger.scrollTo(0);
            previous.setDisable(!result.hasPrevious());
            next.setDisable(!result.hasNext());
            count.setText(result.getTotalElements() + " entries   •   Page " + (page + 1)
                    + " of " + Math.max(1, result.getTotalPages()));
        });
    }

    @FXML private void previous() { load(applied, page - 1); }
    @FXML private void next() { load(applied, page + 1); }

    @FXML private void reverse() {
        LedgerTransaction selected = ledger.getSelectionModel().getSelectedItem();
        if (selected == null) { workspace.error("Select a ledger entry first."); return; }
        if (!workspace.confirm("Reverse transaction",
                selected.getType() + "  " + money(selected.getAmount()) + "\n" + selected.getDescription()
                        + "\n\nA compensating entry will be posted. The original entry stays in history."
                        + "\nA transfer reverses both sides.")) return;
        Filter filter = applied;
        int currentPage = page;
        workspace.load(() -> service.reverse(selected.getId(), "Customer request"), reversals -> {
            load(filter, currentPage);
            workspace.success("Reversal posted (" + reversals.size() + " compensating entr"
                    + (reversals.size() == 1 ? "y" : "ies") + "). Original history is unchanged.");
        });
    }

    @FXML private void export() {
        javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
        chooser.setTitle("Save Finora statement");
        chooser.setInitialFileName("finora-statement.csv");
        chooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("CSV statement", "*.csv"));
        java.io.File file = chooser.showSaveDialog(ledger.getScene().getWindow());
        if (file == null) return;
        Filter filter = applied;
        workspace.load(() -> {
            String csv = service.exportCsv(filter.account, filter.type, filter.from, filter.through);
            try {
                java.nio.file.Files.writeString(file.toPath(), csv);
            } catch (java.io.IOException e) {
                throw new com.finora.exception.BankingException("Could not save the statement file. Choose another location.");
            }
            return file.getName();
        }, name -> workspace.success("Statement saved as " + name + "."));
    }
}
