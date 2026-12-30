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

/** Demo personal loans: eligibility, disbursement, EMI schedule and repayment. */
@Component @Scope("prototype")
public class LoansController {
    @FXML private ComboBox<Account> loanAccount;
    @FXML private ComboBox<Integer> term;
    @FXML private TextField principal, repayAmount;
    @FXML private Label quote, loanSelectedLabel;
    @FXML private Button repayButton;
    @FXML private TableView<Loan> table;

    private final AccountService accounts;
    private final LoanService loans;
    private final Workspace workspace;
    private final Map<Long, String> accountNames = new HashMap<>();

    public LoansController(AccountService accounts, LoanService loans, Workspace workspace) {
        this.accounts = accounts;
        this.loans = loans;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        term.getItems().setAll(3, 6, 12, 18, 24, 36);
        term.setValue(12);
        setup(table, "No loans yet");
        column(table, "Account", 120, l -> accountNames.getOrDefault(l.getAccountId(), ""));
        monetary(table, "Principal (৳)", 130, Loan::getPrincipal, false);
        column(table, "Term", 80, l -> l.getTermMonths() + " mo");
        monetary(table, "Monthly EMI (৳)", 140, Loan::getMonthlyPayment, false);
        monetary(table, "Outstanding (৳)", 140, Loan::getOutstanding, false);
        column(table, "Next due", 105, Loan::getNextDueDate);
        column(table, "Status", 100, Loan::getStatus);
        table.getSelectionModel().selectedItemProperty().addListener((o, old, value) -> describe(value));
        loanAccount.setOnAction(e -> updateQuote());
        principal.textProperty().addListener((o, old, value) -> updateQuote());
        term.setOnAction(e -> updateQuote());
        refresh();
    }

    private Loan current() { return table.getSelectionModel().getSelectedItem(); }

    private void describe(Loan loan) {
        loanSelectedLabel.setText(loan == null ? "Select a loan"
                : "Outstanding " + money(loan.getOutstanding()) + "   ·   EMI " + money(loan.getMonthlyPayment())
                + "   ·   Next due " + loan.getNextDueDate() + "   ·   " + loan.getStatus());
        repayButton.setDisable(loan == null || loan.getStatus() != LoanStatus.ACTIVE);
        if (loan != null && loan.getStatus() == LoanStatus.ACTIVE) {
            repayAmount.setText(loan.getMonthlyPayment().min(loan.getOutstanding()).toPlainString());
        }
    }

    private void updateQuote() {
        Account selected = loanAccount.getValue();
        if (selected == null) { quote.setText("Create or unfreeze an active account first."); return; }
        String limit = "Demo eligibility for this account: up to " + money(loans.eligibilityLimit(selected))
                + " at " + rate(LoanService.DEMO_RATE) + " simple interest.";
        try {
            BigDecimal value = new BigDecimal(principal.getText().strip());
            if (value.signum() > 0 && term.getValue() != null) {
                var preview = new Loan(1L, value, LoanService.DEMO_RATE, term.getValue(),
                        java.time.LocalDateTime.now());
                quote.setText(limit + "\nEMI " + money(preview.getMonthlyPayment()) + " x " + term.getValue()
                        + " months · total payable " + money(preview.getTotalPayable())
                        + " (interest " + money(preview.totalInterest()) + ").");
                return;
            }
        } catch (RuntimeException ignored) {
            // Quote updates while typing; the apply action validates properly.
        }
        quote.setText(limit);
    }

    private Long pendingSelectId;

    @FXML private void refresh() {
        Long keepId = pendingSelectId != null ? pendingSelectId
                : current() == null ? null : current().getId();
        pendingSelectId = null;
        workspace.load(() -> new Object[]{accounts.list(), loans.list()}, data -> {
            @SuppressWarnings("unchecked") var list = (List<Account>) data[0];
            @SuppressWarnings("unchecked") var rows = (List<Loan>) data[1];
            list.forEach(a -> accountNames.put(a.getId(), a.getAccountNumber()));
            accountPicker(loanAccount, list.stream().filter(a -> a.getStatus() == AccountStatus.ACTIVE).toList(), null, false);
            table.getItems().setAll(rows);
            rows.stream().filter(l -> l.getId().equals(keepId)).findFirst()
                    .ifPresentOrElse(l -> table.getSelectionModel().select(l),
                            () -> table.getSelectionModel().selectFirst());
            describe(current());
            updateQuote();
        });
    }

    @FXML private void apply() {
        Account selected = loanAccount.getValue();
        if (selected == null) { workspace.error("Create or unfreeze an active account first."); return; }
        BigDecimal value = parseAmount(principal.getText(), workspace);
        if (value == null) return;
        if (!workspace.confirm("Confirm demo loan", quote.getText()
                + "\n\nThe principal is credited to " + selected.getAccountNumber() + " immediately.")) return;
        workspace.load(() -> loans.apply(selected.getId(), value, term.getValue()), loan -> {
            principal.clear();
            pendingSelectId = loan.getId();
            refresh();
            workspace.success("Loan disbursed. EMI " + money(loan.getMonthlyPayment())
                    + ", first due " + loan.getNextDueDate() + ".");
        });
    }

    @FXML private void repay() {
        Loan loan = current();
        if (loan == null) { workspace.error("Select a loan first."); return; }
        BigDecimal value = parseAmount(repayAmount.getText(), workspace);
        if (value == null) return;
        if (!workspace.confirm("Confirm repayment", money(value) + " from "
                + accountNames.getOrDefault(loan.getAccountId(), "the linked account")
                + "\nOutstanding before: " + money(loan.getOutstanding()))) return;
        workspace.load(() -> loans.repay(loan.getId(), value), entry -> {
            refresh();
            workspace.success("Repayment recorded. Account balance " + money(entry.getBalanceAfter()) + ".");
        });
    }
}
