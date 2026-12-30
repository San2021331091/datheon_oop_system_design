package com.finora.ui.controller;

import com.finora.domain.*;
import com.finora.service.*;
import com.finora.ui.navigation.Workspace;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.finora.ui.controller.Views.*;

/** Demo debit cards: issue, freeze/unfreeze, block, daily limit, simulated purchase. */
@Component @Scope("prototype")
public class CardsController {
    @FXML private ComboBox<Account> cardAccount;
    @FXML private TextField limit, purchaseAmount, merchant;
    @FXML private TableView<BankCard> table;
    @FXML private Label cardSelectedLabel, blockedNote, inactiveNote, limitHint;
    @FXML private Button issueCard, setLimitButton, activateCard, freezeCard, unfreezeCard, blockCard, unblockCard, purchaseButton;

    private final AccountService accounts;
    private final CardService cards;
    private final Workspace workspace;
    private final Map<Long, String> accountNames = new HashMap<>();
    private final Map<Long, Account> accountsById = new HashMap<>();
    private String suggestedLimit;

    public CardsController(AccountService accounts, CardService cards, Workspace workspace) {
        this.accounts = accounts;
        this.cards = cards;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        setup(table, "No cards yet. Issue a demo card above.");
        column(table, "Card", 190, BankCard::maskedNumber);
        column(table, "Holder", 170, BankCard::getHolderName);
        column(table, "Account", 120, c -> accountNames.getOrDefault(c.getAccountId(), ""));
        column(table, "Status", 100, BankCard::getStatus);
        monetary(table, "Daily limit (৳)", 130, BankCard::getDailyLimit, false);
        monetary(table, "Spent today (৳)", 130, c -> c.spentOn(LocalDate.now()), false);
        column(table, "Expires", 105, BankCard::getExpiryDate);
        table.getSelectionModel().selectedItemProperty().addListener((o, old, value) -> describe(value));
        cardAccount.valueProperty().addListener((o, old, value) -> updateLimitHint());
        refresh();
    }

    private BankCard current() { return table.getSelectionModel().getSelectedItem(); }

    /**
     * Daily limit is capped at 25% of the linked balance. Show that maximum
     * and suggest the smaller of \u09f320,000 and the cap, without overwriting
     * a value the admin typed.
     */
    private void updateLimitHint() {
        Account selected = cardAccount.getValue();
        BankCard card = current();
        Account cardAccountRow = card == null ? null : accountsById.get(card.getAccountId());
        StringBuilder hint = new StringBuilder();
        if (selected != null) {
            BigDecimal maximum = CardService.maximumDailyLimit(selected.getBalance());
            hint.append("Maximum for ").append(selected.getAccountNumber())
                    .append(": ").append(money(maximum)).append(" (25% of balance)");
            BigDecimal suggested = maximum.min(new BigDecimal("20000"));
            String text = suggested.stripTrailingZeros().toPlainString();
            String currentText = limit.getText() == null ? "" : limit.getText().strip();
            if (currentText.isEmpty() || currentText.equals(suggestedLimit)
                    || (currentText.equals("20000") && suggested.compareTo(new BigDecimal("20000")) < 0)) {
                limit.setText(suggested.signum() > 0 ? text : "");
            }
            suggestedLimit = text;
        }
        if (cardAccountRow != null && (selected == null
                || !cardAccountRow.getId().equals(selected.getId()))) {
            if (!hint.isEmpty()) hint.append("   \u00b7   ");
            hint.append("Selected card: ")
                    .append(money(CardService.maximumDailyLimit(cardAccountRow.getBalance())));
        }
        limitHint.setText(hint.toString());
        boolean show = !hint.isEmpty();
        limitHint.setVisible(show);
        limitHint.setManaged(show);
    }

    private void describe(BankCard card) {
        cardSelectedLabel.setText(card == null ? "Select a card"
                : card.maskedNumber() + "   ·   " + card.getStatus()
                + "   ·   Daily limit " + money(card.getDailyLimit())
                + "   ·   Spent today " + money(card.spentOn(LocalDate.now())));
        // State-aware actions: a blocked card can never be unfrozen, a frozen
        // card cannot be frozen again or used for purchases, and so on.
        CardStatus status = card == null ? null : card.getStatus();
        activateCard.setDisable(status != CardStatus.INACTIVE);
        freezeCard.setDisable(status != CardStatus.ACTIVE);
        unfreezeCard.setDisable(status != CardStatus.FROZEN);
        blockCard.setDisable(card == null || status == CardStatus.BLOCKED);
        unblockCard.setDisable(status != CardStatus.BLOCKED);
        setLimitButton.setDisable(status != CardStatus.ACTIVE && status != CardStatus.FROZEN);
        purchaseButton.setDisable(status != CardStatus.ACTIVE);
        boolean blocked = status == CardStatus.BLOCKED;
        blockedNote.setVisible(blocked);
        blockedNote.setManaged(blocked);
        boolean inactive = status == CardStatus.INACTIVE;
        inactiveNote.setVisible(inactive);
        inactiveNote.setManaged(inactive);
        issueCard.setDisable(false);
        updateLimitHint();
    }

    private Long pendingSelectId;

    @FXML private void refresh() {
        // Preserve the selected card across refreshes (by id); after issuing,
        // the NEW card becomes selected instead of jumping back to the oldest.
        Long keepId = pendingSelectId != null ? pendingSelectId
                : current() == null ? null : current().getId();
        pendingSelectId = null;
        workspace.load(() -> new Object[]{accounts.list(), cards.list()}, data -> {
            @SuppressWarnings("unchecked") var list = (List<Account>) data[0];
            @SuppressWarnings("unchecked") var rows = new java.util.ArrayList<>((List<BankCard>) data[1]);
            java.util.Collections.reverse(rows); // newest card first
            list.forEach(a -> { accountNames.put(a.getId(), a.getAccountNumber()); accountsById.put(a.getId(), a); });
            accountPicker(cardAccount, list.stream().filter(a -> a.getStatus() == AccountStatus.ACTIVE).toList(), null, false);
            table.getItems().setAll(rows);
            rows.stream().filter(c -> c.getId().equals(keepId)).findFirst()
                    .ifPresentOrElse(c -> table.getSelectionModel().select(c),
                            () -> table.getSelectionModel().selectFirst());
            describe(current());
            updateLimitHint();
        });
    }

    @FXML private void issue() {
        Account selected = cardAccount.getValue();
        if (selected == null) { workspace.error("Create or unfreeze an active account first."); return; }
        BigDecimal value = parseAmount(limit.getText(), workspace);
        if (value == null) return;
        if (!workspace.confirm("Issue demo card", "Linked to " + selected.getAccountNumber()
                + "\nDaily limit " + money(value) + "\nOnly the last four digits are stored. No PIN.")) return;
        workspace.load(() -> cards.issue(selected.getId(), value), card -> {
            pendingSelectId = card.getId();
            refresh();
            workspace.success("Demo card issued: " + card.maskedNumber() + ". Activate it before use.");
        });
    }

    private void act(String title, String summary, java.util.function.Consumer<Long> action, String done) {
        BankCard card = current();
        if (card == null) { workspace.error("Select a card first."); return; }
        if (!workspace.confirm(title, summary + "\n" + card.maskedNumber())) return;
        workspace.load(() -> { action.accept(card.getId()); return null; }, ignored -> {
            refresh();
            workspace.success(done);
        });
    }

    @FXML private void activate() { act("Activate card", "The card becomes ready for purchases.", cards::activate, "Card activated. It is ready to use."); }
    @FXML private void freeze() { act("Freeze card", "The card cannot be used until you unfreeze it.", cards::freeze, "Card frozen."); }
    @FXML private void unfreeze() { act("Unfreeze card", "The card can be used again.", cards::unfreeze, "Card unfrozen."); }
    @FXML private void block() { act("Block card", "The card cannot be used while blocked. An admin can unblock it later.", cards::block, "Card blocked."); }
    @FXML private void unblock() { act("Unblock card", "Admin reactivation: this blocked card becomes Active again and can be used for purchases.", cards::unblock, "Card unblocked and active again."); }

    @FXML private void setLimit() {
        BankCard card = current();
        if (card == null) { workspace.error("Select a card first."); return; }
        BigDecimal value = parseAmount(limit.getText(), workspace);
        if (value == null) return;
        workspace.load(() -> { cards.setDailyLimit(card.getId(), value); return null; }, ignored -> {
            refresh();
            workspace.success("Daily limit updated to " + money(value) + ".");
        });
    }

    @FXML private void purchase() {
        BankCard card = current();
        if (card == null) { workspace.error("Select a card first."); return; }
        BigDecimal value = parseAmount(purchaseAmount.getText(), workspace);
        if (value == null) return;
        String name = merchant.getText().strip();
        if (!workspace.confirm("Confirm card payment", money(value) + " at "
                + (name.isBlank() ? "Demo merchant" : name) + "\nCard " + card.maskedNumber())) return;
        workspace.load(() -> cards.purchase(card.getId(), value, name), entry -> {
            purchaseAmount.clear();
            merchant.clear();
            refresh();
            workspace.success("Card payment complete. Account balance " + money(entry.getBalanceAfter()) + ".");
        });
    }
}
