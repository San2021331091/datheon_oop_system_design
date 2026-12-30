package com.finora.ui.controller;

import com.finora.config.Policies;
import com.finora.domain.*;
import com.finora.service.AccountService;
import com.finora.ui.navigation.Workspace;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.Locale;

import static com.finora.ui.controller.Views.*;

@Component @Scope("prototype")
public class AccountsController {
    @FXML private TableView<Account> accounts;
    @FXML private TextField search, holder;
    @FXML private ComboBox<String> filter;
    @FXML private ComboBox<AccountType> type;
    @FXML private VBox createForm, details;
    @FXML private FlowPane actions;
    @FXML private Label heading, name, policy, newPolicy;
    @FXML private Button freezeAccount, unfreezeAccount, closeAccount;
    private final AccountService service;
    private final Workspace workspace;
    private final Policies policies;
    private final ObservableList<Account> all = FXCollections.observableArrayList();
    private final FilteredList<Account> matches = new FilteredList<>(all);

    public AccountsController(AccountService service, Workspace workspace, Policies policies) {
        this.service = service;
        this.workspace = workspace;
        this.policies = policies;
    }

    @FXML private void initialize() {
        setup(accounts, "No matching accounts");
        column(accounts, "Account number", 198, Account::getAccountNumber);
        column(accounts, "Holder", 245, Account::getAccountHolderName);
        column(accounts, "Account type", 160, Account::type);
        monetary(accounts, "Balance (৳)", 180, Account::getBalance, false);
        column(accounts, "Status", 125, Account::getStatus);
        SortedList<Account> sorted = new SortedList<>(matches);
        sorted.comparatorProperty().bind(accounts.comparatorProperty());
        accounts.setItems(sorted);
        search.textProperty().addListener((o, old, value) -> filter());
        filter.getItems().add("All account types");
        for (AccountType item : AccountType.values()) filter.getItems().add(item.toString());
        filter.getSelectionModel().selectFirst();
        filter.setOnAction(e -> filter());
        type.getItems().setAll(AccountType.values());
        type.valueProperty().addListener((obs, old, value) -> newPolicy.setText(
                Views.policy(policies.open(value, "Demo", "Demo", LocalDateTime.MIN))));
        type.getSelectionModel().selectFirst();
        createForm.managedProperty().bind(createForm.visibleProperty());
        details.managedProperty().bind(details.visibleProperty());
        accounts.getSelectionModel().selectedItemProperty().addListener((obs, old, value) -> describe(value));
        cancel();
        workspace.load(service::list, list -> {
            all.setAll(list);
            accounts.getSelectionModel().selectFirst();
            list.stream().filter(a -> a.getId().equals(workspace.accountId())).findFirst().ifPresent(this::select);
            if (workspace.creating() || list.isEmpty()) create();
        });
    }

    private void select(Account account) {
        accounts.getSelectionModel().select(account);
        accounts.scrollTo(account);
        cancel();
    }

    private void filter() {
        String term = search.getText().strip().toLowerCase(Locale.ROOT);
        String selected = filter.getValue();
        matches.setPredicate(a -> (filter.getSelectionModel().getSelectedIndex() == 0 || a.type().toString().equals(selected))
                && (a.getAccountNumber() + " " + a.getAccountHolderName()).toLowerCase(Locale.ROOT).contains(term));
        accounts.getSelectionModel().selectFirst();
        describe(current());
    }

    @FXML private void clear() {
        search.clear();
        filter.getSelectionModel().selectFirst();
    }

    private Account current() { return accounts.getSelectionModel().getSelectedItem(); }

    private void describe(Account selected) {
        name.setText(selected == null ? "Select an account" : selected.getAccountHolderName() + "   ·   "
                + selected.getAccountNumber() + "   ·   " + money(selected.getBalance()));
        policy.setText(selected == null ? "" : selected.type() + "   •   " + Views.policy(selected)
                + "   •   Status " + selected.getStatus());
        actions.setDisable(selected == null);
        if (freezeAccount != null) {
            freezeAccount.setDisable(selected == null || selected.getStatus() != AccountStatus.ACTIVE);
            unfreezeAccount.setDisable(selected == null || selected.getStatus() != AccountStatus.FROZEN);
            closeAccount.setDisable(selected == null || selected.getStatus() == AccountStatus.CLOSED);
        }
    }

    @FXML private void create() {
        heading.setText("Create Account");
        details.setVisible(false);
        createForm.setVisible(true);
        holder.requestFocus();
    }

    @FXML private void cancel() {
        holder.clear();
        heading.setText("Account Details");
        createForm.setVisible(false);
        details.setVisible(true);
        describe(current());
    }

    @FXML private void save() {
        AccountType selected = type.getValue();
        String value = holder.getText();
        workspace.load(() -> service.create(selected, value), account -> {
            clear();
            all.add(account);
            select(account);
            workspace.success("Opened " + account.getAccountNumber() + ". Deposit funds to get started.");
        });
    }

    private void reloadKeeping(long id, String message) {
        workspace.load(service::list, list -> {
            all.setAll(list);
            list.stream().filter(a -> a.getId() == id).findFirst().ifPresent(this::select);
            workspace.success(message);
        });
    }

    @FXML private void freeze() {
        Account selected = current();
        if (!workspace.confirm("Freeze account", selected.getAccountNumber()
                + "\nDeposits, withdrawals, transfers and payments will be blocked until you unfreeze it.")) return;
        workspace.load(() -> service.freeze(selected.getId()),
                account -> reloadKeeping(account.getId(), "Account frozen."));
    }

    @FXML private void unfreeze() {
        Account selected = current();
        if (!workspace.confirm("Unfreeze account", selected.getAccountNumber() + " will become active again.")) return;
        workspace.load(() -> service.unfreeze(selected.getId()),
                account -> reloadKeeping(account.getId(), "Account unfrozen."));
    }

    @FXML private void close() {
        Account selected = current();
        if (!workspace.confirm("Close account", selected.getAccountNumber()
                + "\nOnly a zero-balance account with no active loan, goal money or scheduled payment can close."
                + "\nLinked cards will be blocked. Ledger history is kept.")) return;
        workspace.load(() -> service.close(selected.getId()),
                account -> reloadKeeping(account.getId(), "Account closed."));
    }

    @FXML private void deposit() { workspace.transact(current().getId(), TransactionType.DEPOSIT); }
    @FXML private void withdraw() { workspace.transact(current().getId(), TransactionType.WITHDRAWAL); }
    @FXML private void history() { workspace.history(current().getId()); }
}
