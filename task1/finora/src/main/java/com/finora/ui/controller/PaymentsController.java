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
import java.util.List;

import static com.finora.ui.controller.Views.*;

/**
 * Send money and pay bills: internal transfer, saved beneficiaries
 * (bank / mobile wallet / biller) — modelled on bKash, Citytouch and Astha.
 */
@Component @Scope("prototype")
public class PaymentsController {
    @FXML private ComboBox<String> mode;
    @FXML private ComboBox<Account> from, to;
    @FXML private ComboBox<Beneficiary> beneficiary;
    @FXML private ComboBox<String> category;
    @FXML private TextField amount, description;
    @FXML private Label fromBalance, destinationLabel;
    @FXML private VBox toBox, beneficiaryBox, categoryBox;
    @FXML private TableView<Beneficiary> beneficiaries;
    @FXML private TextField newName, newProvider, newReference;
    @FXML private ComboBox<BeneficiaryType> newType;

    private final AccountService accounts;
    private final PaymentService payments;
    private final Workspace workspace;

    private static final List<String> CATEGORIES = List.of(
            "Electricity", "Water", "Gas", "Internet", "Mobile recharge",
            "Tuition fee", "Insurance", "Credit card bill", "Other bill");

    public PaymentsController(AccountService accounts, PaymentService payments, Workspace workspace) {
        this.accounts = accounts;
        this.payments = payments;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        mode.getItems().setAll("Transfer to a Finora account", "Pay a saved beneficiary / bill");
        mode.getSelectionModel().selectFirst();
        mode.setOnAction(e -> display());
        category.getItems().setAll(CATEGORIES);
        category.getSelectionModel().selectFirst();
        newType.getItems().setAll(BeneficiaryType.values());
        newType.getSelectionModel().select(BeneficiaryType.BILLER);
        from.setOnAction(e -> display());
        setup(beneficiaries, "No beneficiaries yet. Add one below.");
        column(beneficiaries, "Name", 170, Beneficiary::getName);
        column(beneficiaries, "Type", 130, Beneficiary::getType);
        column(beneficiaries, "Bank / wallet / biller", 190, Beneficiary::getProvider);
        column(beneficiaries, "Reference", 110, Beneficiary::maskedReference);
        column(beneficiaries, "Status", 90, b -> b.isActive() ? "Active" : "Inactive");
        refresh();
    }

    private boolean transferMode() { return mode.getSelectionModel().getSelectedIndex() == 0; }

    private void display() {
        toBox.setVisible(transferMode());
        toBox.setManaged(transferMode());
        beneficiaryBox.setVisible(!transferMode());
        beneficiaryBox.setManaged(!transferMode());
        categoryBox.setVisible(!transferMode());
        categoryBox.setManaged(!transferMode());
        destinationLabel.setText(transferMode() ? "To account" : "Beneficiary");
        Account selected = from.getValue();
        fromBalance.setText(selected == null ? "No active account available"
                : selected.getAccountHolderName() + "   ·   " + selected.getStatus()
                + "   ·   Balance " + money(selected.getBalance()));
    }

    @FXML private void refresh() {
        Long fromId = from.getValue() == null ? null : from.getValue().getId();
        workspace.load(() -> new Object[]{accounts.list(), payments.beneficiaries()}, data -> {
            @SuppressWarnings("unchecked") var list = (List<Account>) data[0];
            @SuppressWarnings("unchecked") var saved = (List<Beneficiary>) data[1];
            var activeAccounts = list.stream().filter(a -> a.getStatus() == AccountStatus.ACTIVE).toList();
            accountPicker(from, activeAccounts, fromId, false);
            accountPicker(to, activeAccounts, null, false);
            if (activeAccounts.size() > 1) to.setValue(activeAccounts.get(1));
            beneficiaryPicker(beneficiary, saved);
            beneficiaries.getItems().setAll(saved);
            display();
        });
    }

    @FXML private void review() {
        Account source = from.getValue();
        if (source == null) { workspace.error("Create or unfreeze an active account first."); return; }
        BigDecimal value = parseAmount(amount.getText(), workspace);
        if (value == null) return;
        String note = description.getText().strip();
        if (note.length() > 200) { workspace.error("Description exceeds 200 characters."); return; }
        if (transferMode()) {
            Account destination = to.getValue();
            if (destination == null) { workspace.error("Choose a destination account."); return; }
            if (destination.getId().equals(source.getId())) {
                workspace.error("Choose a different destination account.");
                return;
            }
            if (!workspace.confirm("Confirm transfer",
                    "From " + source.getAccountNumber() + " (" + source.getAccountHolderName() + ")\n"
                            + "To " + destination.getAccountNumber() + " (" + destination.getAccountHolderName() + ")\n"
                            + "Amount " + money(value) + "\n" + note)) return;
            workspace.load(() -> payments.transfer(source.getId(), destination.getId(), value, note), result -> {
                amount.clear();
                description.clear();
                refresh();
                workspace.success("Transfer complete. New balance " + money(result.debit().getBalanceAfter()) + ".");
            });
        } else {
            Beneficiary destination = beneficiary.getValue();
            if (destination == null) { workspace.error("Add and select a beneficiary first."); return; }
            if (!destination.isActive()) { workspace.error("Beneficiary is inactive. Add the beneficiary again to pay them."); return; }
            String chosenCategory = destination.getType() == BeneficiaryType.BILLER ? category.getValue() : "Transfer";
            if (!workspace.confirm("Confirm payment",
                    "From " + source.getAccountNumber() + "\n"
                            + "To " + destination.getName() + " · " + destination.getProvider()
                            + " " + destination.maskedReference() + "\n"
                            + "Category " + chosenCategory + "\nAmount " + money(value) + "\n" + note)) return;
            workspace.load(() -> payments.payBeneficiary(source.getId(), destination.getId(), value, chosenCategory, note), entry -> {
                amount.clear();
                description.clear();
                refresh();
                workspace.success("Payment complete. New balance " + money(entry.getBalanceAfter()) + ".");
            });
        }
    }

    @FXML private void addBeneficiary() {
        String name = newName.getText();
        String provider = newProvider.getText();
        String reference = newReference.getText();
        BeneficiaryType type = newType.getValue();
        workspace.load(() -> payments.addBeneficiary(name, type, provider, reference), saved -> {
            newName.clear();
            newProvider.clear();
            newReference.clear();
            refresh();
            workspace.success("Beneficiary saved: " + saved.getName() + " " + saved.maskedReference() + ".");
        });
    }

    @FXML private void removeBeneficiary() {
        Beneficiary selected = beneficiaries.getSelectionModel().getSelectedItem();
        if (selected == null) { workspace.error("Select a beneficiary in the table first."); return; }
        if (!workspace.confirm("Remove beneficiary", selected.getName() + " · " + selected.getProvider()
                + " " + selected.maskedReference() + "\nPast payments stay in the ledger.")) return;
        workspace.load(() -> { payments.deactivateBeneficiary(selected.getId()); return null; }, ignored -> {
            refresh();
            workspace.success("Beneficiary removed.");
        });
    }
}
