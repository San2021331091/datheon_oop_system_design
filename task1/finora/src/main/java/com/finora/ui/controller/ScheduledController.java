package com.finora.ui.controller;

import com.finora.domain.*;
import com.finora.service.*;
import com.finora.ui.navigation.Workspace;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.finora.ui.controller.Views.*;

/** Standing instructions: recurring transfers and bill payments, run on demand. */
@Component @Scope("prototype")
public class ScheduledController {
    @FXML private ComboBox<Account> from, to;
    @FXML private ComboBox<Beneficiary> beneficiary;
    @FXML private ComboBox<String> destination, category;
    @FXML private ComboBox<PaymentFrequency> frequency;
    @FXML private TextField amount, description;
    @FXML private DatePicker firstDue, endDate;
    @FXML private VBox toBox, beneficiaryBox;
    @FXML private TableView<ScheduledPayment> table;
    @FXML private Label dueLabel;
    @FXML private Button cancelButton;

    private final AccountService accounts;
    private final PaymentService payments;
    private final ScheduledPaymentService scheduled;
    private final Workspace workspace;
    private final Map<Long, String> accountNames = new HashMap<>();
    private final Map<Long, String> beneficiaryNames = new HashMap<>();

    public ScheduledController(AccountService accounts, PaymentService payments,
                               ScheduledPaymentService scheduled, Workspace workspace) {
        this.accounts = accounts;
        this.payments = payments;
        this.scheduled = scheduled;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        destination.getItems().setAll("Finora account", "Saved beneficiary / bill");
        destination.getSelectionModel().select(1);
        destination.setOnAction(e -> display());
        category.getItems().setAll("Electricity", "Water", "Gas", "Internet", "Mobile recharge",
                "Tuition fee", "Insurance", "Credit card bill", "Other bill", "Transfer");
        category.getSelectionModel().selectFirst();
        frequency.getItems().setAll(PaymentFrequency.values());
        frequency.setValue(PaymentFrequency.MONTHLY);
        firstDue.setValue(LocalDate.now().plusDays(1));
        setup(table, "No scheduled payments yet");
        column(table, "From", 120, p -> accountNames.getOrDefault(p.getFromAccountId(), ""));
        column(table, "To", 190, p -> p.getToAccountId() != null
                ? accountNames.getOrDefault(p.getToAccountId(), "")
                : beneficiaryNames.getOrDefault(p.getBeneficiaryId(), ""));
        monetary(table, "Amount (৳)", 110, ScheduledPayment::getAmount, false);
        column(table, "Repeats", 90, ScheduledPayment::getFrequency);
        column(table, "Next due", 105, ScheduledPayment::getNextDueDate);
        column(table, "Status", 100, ScheduledPayment::getStatus);
        column(table, "Note", 220, p -> p.getLastError() == null ? p.getDescription() : "Failed: " + p.getLastError());
        table.getSelectionModel().selectedItemProperty().addListener((o, old, value) ->
                cancelButton.setDisable(value == null || value.getStatus() != ScheduledStatus.ACTIVE));
        cancelButton.setDisable(true);
        refresh();
    }

    private boolean toAccount() { return destination.getSelectionModel().getSelectedIndex() == 0; }

    private void display() {
        toBox.setVisible(toAccount());
        toBox.setManaged(toAccount());
        beneficiaryBox.setVisible(!toAccount());
        beneficiaryBox.setManaged(!toAccount());
    }

    private Long pendingSelectId;

    @FXML private void refresh() {
        var selectedNow = table.getSelectionModel().getSelectedItem();
        Long keepId = pendingSelectId != null ? pendingSelectId
                : selectedNow == null ? null : selectedNow.getId();
        pendingSelectId = null;
        workspace.load(() -> new Object[]{accounts.list(), payments.beneficiaries(), scheduled.list()}, data -> {
            @SuppressWarnings("unchecked") var list = (List<Account>) data[0];
            @SuppressWarnings("unchecked") var saved = (List<Beneficiary>) data[1];
            @SuppressWarnings("unchecked") var rows = (List<ScheduledPayment>) data[2];
            list.forEach(a -> accountNames.put(a.getId(), a.getAccountNumber()));
            saved.forEach(b -> beneficiaryNames.put(b.getId(), b.getName() + " · " + b.getProvider()));
            var activeAccounts = list.stream().filter(a -> a.getStatus() == AccountStatus.ACTIVE).toList();
            accountPicker(from, activeAccounts, null, false);
            accountPicker(to, activeAccounts, null, false);
            if (activeAccounts.size() > 1) to.setValue(activeAccounts.get(1));
            beneficiaryPicker(beneficiary, saved);
            table.getItems().setAll(rows);
            rows.stream().filter(r -> r.getId().equals(keepId)).findFirst()
                    .ifPresentOrElse(r -> table.getSelectionModel().select(r),
                            () -> table.getSelectionModel().selectFirst());
            long due = rows.stream().filter(p -> p.isDue(LocalDate.now())).count();
            dueLabel.setText(due == 0 ? "Nothing due today." : due + " payment(s) due now.");
            display();
        });
    }

    @FXML private void create() {
        Account source = from.getValue();
        if (source == null) { workspace.error("Create or unfreeze an active account first."); return; }
        BigDecimal value = parseAmount(amount.getText(), workspace);
        if (value == null) return;
        Long toId = null;
        Long beneficiaryId = null;
        String destinationName;
        if (toAccount()) {
            if (to.getValue() == null) { workspace.error("Choose an active destination account."); return; }
            toId = to.getValue().getId();
            destinationName = to.getValue().getAccountNumber();
        } else {
            if (beneficiary.getValue() == null) { workspace.error("Add a beneficiary in the Pay & Transfer tab first."); return; }
            beneficiaryId = beneficiary.getValue().getId();
            destinationName = beneficiary.getValue().getName();
        }
        if (!workspace.confirm("Create scheduled payment",
                money(value) + " " + frequency.getValue().toString().toLowerCase()
                        + " from " + source.getAccountNumber() + " to " + destinationName
                        + "\nFirst payment " + firstDue.getValue()
                        + (endDate.getValue() == null ? "" : "\nEnds " + endDate.getValue()))) return;
        Long finalToId = toId;
        Long finalBeneficiaryId = beneficiaryId;
        String note = description.getText().strip();
        workspace.load(() -> scheduled.create(source.getId(), finalToId, finalBeneficiaryId, value, note,
                category.getValue(), frequency.getValue(), firstDue.getValue(), endDate.getValue()), saved -> {
            amount.clear();
            description.clear();
            pendingSelectId = saved.getId();
            refresh();
            workspace.success("Scheduled payment created. First due " + saved.getNextDueDate() + ".");
        });
    }

    @FXML private void cancel() {
        ScheduledPayment selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) { workspace.error("Select a scheduled payment first."); return; }
        if (!workspace.confirm("Cancel scheduled payment",
                money(selected.getAmount()) + " " + selected.getFrequency().toString().toLowerCase()
                        + ", next due " + selected.getNextDueDate())) return;
        workspace.load(() -> { scheduled.cancel(selected.getId()); return null; }, ignored -> {
            refresh();
            workspace.success("Scheduled payment cancelled.");
        });
    }

    @FXML private void processDue() {
        if (!workspace.confirm("Process due payments",
                "Every active scheduled payment due today or earlier will be sent now.\n"
                        + "Monthly interest and fees are not processed here.")) return;
        workspace.load(scheduled::processDue, result -> {
            refresh();
            if (result.processed() == 0 && result.failed() == 0) {
                workspace.success("Nothing was due.");
            } else {
                workspace.success("Processed " + result.processed() + " payment(s)"
                        + (result.failed() > 0 ? ", " + result.failed() + " failed and stayed due. See the Note column." : "."));
            }
        });
    }
}
