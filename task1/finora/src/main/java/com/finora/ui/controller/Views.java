package com.finora.ui.controller;

import com.finora.domain.*;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.StringConverter;
import org.kordamp.ikonli.bootstrapicons.BootstrapIcons;
import org.kordamp.ikonli.javafx.FontIcon;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;

final class Views {
    private Views() {}
    static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    static String amount(BigDecimal value) { return String.format(Locale.US, "%,.2f", value); }
    static String money(BigDecimal value) { return "৳ " + amount(value); }
    static String rate(BigDecimal value) { return value.movePointRight(2).stripTrailingZeros().toPlainString() + "% p.a."; }

    static String policy(Account account) {
        return switch (account) {
            case SavingsAccount s -> rate(s.getSavingsRate()) + " interest  •  Minimum balance " + money(s.getMinimumBalance());
            case CheckingAccount c -> "Overdraft " + money(c.getOverdraftLimit()) + "  •  Monthly fee " + money(c.getMaintenanceFee());
            case HighYieldAccount h -> rate(h.getHighYieldRate()) + " on balances of " + money(h.getQualifyingBalance()) + " or more";
            default -> throw new IllegalArgumentException("Unknown account type");
        };
    }

    static String shortPolicy(Account account) {
        return switch (account) {
            case SavingsAccount s -> "Interest " + rate(s.getSavingsRate());
            case HighYieldAccount h -> "Interest " + rate(h.getHighYieldRate());
            default -> "No interest";
        };
    }

    static FontIcon icon(BootstrapIcons icon, int size) { return FontIcon.of(icon, size); }

    static Label text(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        return label;
    }

    static void accountPicker(ComboBox<Account> picker, List<Account> choices, Long selected, boolean allowAll) {
        picker.setConverter(new StringConverter<>() {
            @Override public String toString(Account value) {
                if (value == null) return allowAll ? "All accounts" : "Select an account";
                return value.getAccountNumber() + "  ·  " + value.getAccountHolderName() + "  ·  " + value.type();
            }
            @Override public Account fromString(String text) { throw new UnsupportedOperationException(); }
        });
        var items = FXCollections.observableArrayList(choices);
        if (allowAll) items.addFirst(null);
        picker.setItems(items);
        picker.setPromptText(allowAll ? "All accounts" : "Select an account");
        if (selected != null) choices.stream().filter(a -> selected.equals(a.getId())).findFirst().ifPresent(picker::setValue);
        else if (!allowAll && !choices.isEmpty()) picker.setValue(choices.getFirst());
    }

    static <T, V> TableColumn<T, V> column(TableView<T> table, String title, int width, Function<T, V> get) {
        TableColumn<T, V> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        // Keep columns readable at narrow widths: the table scrolls
        // horizontally inside its panel instead of crushing every column.
        column.setMinWidth(Math.round(width * 0.8));
        column.setCellValueFactory(row -> new ReadOnlyObjectWrapper<>(get.apply(row.getValue())));
        column.setReorderable(false);
        table.getColumns().add(column);
        return column;
    }

    static <T> void setup(TableView<T> table, String empty) {
        // The table itself may shrink below the sum of column widths; its
        // own horizontal scrollbar then reveals the remaining columns
        // instead of the whole panel overflowing the page.
        table.setMinWidth(0);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(text(empty, "muted"));
    }

    static <T> void monetary(TableView<T> table, String title, int width, Function<T, BigDecimal> get, boolean colored) {
        column(table, title, width, get).setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(BigDecimal value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : amount(value));
                setStyle("-fx-alignment: center-right;");
                if (!empty && colored && getTableRow().getItem() instanceof LedgerTransaction tx) {
                    setStyle("-fx-alignment: center-right; -fx-font-weight:bold; -fx-text-fill:" + switch (tx.getType()) {
                        case DEPOSIT, TRANSFER_IN, GOAL_WITHDRAWAL, LOAN_DISBURSEMENT, REVERSAL_CREDIT -> "#047857";
                        case WITHDRAWAL, TRANSFER_OUT, BILL_PAYMENT, CARD_PAYMENT, REVERSAL_DEBIT -> "#c2410c";
                        case INTEREST -> "#0f766e";
                        case FEE, LOAN_REPAYMENT, GOAL_DEPOSIT -> "#92400e";
                    });
                }
            }
        });
    }

    static void ledgerTable(TableView<LedgerTransaction> table, Map<Long, String> accounts, boolean details) {
        setup(table, "No transactions to display");
        var date = column(table, "Date", details ? 155 : 141, LedgerTransaction::getPostedAt);
        date.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(LocalDateTime value, boolean empty) {
                super.updateItem(value, empty);
                textProperty().unbind();
                setTooltip(null);
                if (empty) { setText(null); return; }
                String full = value.format(TIMESTAMP);
                setTooltip(new Tooltip(full));
                textProperty().bind(Bindings.when(widthProperty().lessThan(128))
                        .then(value.format(DateTimeFormatter.ofPattern("MMM dd HH:mm", Locale.ENGLISH))).otherwise(full));
            }
        });
        if (details) column(table, "Account", 156, t -> accounts.get(t.getAccountId()));
        column(table, "Type", details ? 105 : 95, LedgerTransaction::getType);
        monetary(table, details ? "Amount (৳)" : "Amount", 108, LedgerTransaction::getAmount, true);
        monetary(table, details ? "Balance (৳)" : "Balance", 115, LedgerTransaction::getBalanceAfter, false);
        if (details) column(table, "Category", 110, t -> t.getCategory() == null ? "" : t.getCategory());
        if (details) column(table, "Description", 225, LedgerTransaction::getDescription);
        table.getColumns().forEach(c -> c.setSortable(false));
    }

    /** Parse a positive BDT amount with up to two decimals; returns null after showing a friendly error. */
    static BigDecimal parseAmount(String input, com.finora.ui.navigation.Workspace workspace) {
        String value = input == null ? "" : input.strip();
        if (!value.matches("[0-9]{1,17}(\\.[0-9]{1,2})?")) {
            workspace.error("Enter an amount with up to two decimal places, for example 150.25.");
            return null;
        }
        try {
            return Money.positive(new BigDecimal(value));
        } catch (com.finora.exception.BankingException e) {
            workspace.error(e.getMessage());
            return null;
        }
    }

    static void beneficiaryPicker(ComboBox<Beneficiary> picker, List<Beneficiary> choices) {
        picker.setConverter(new StringConverter<>() {
            @Override public String toString(Beneficiary value) {
                if (value == null) return "Select a beneficiary";
                return value.getName() + "  ·  " + value.getProvider() + "  ·  " + value.maskedReference()
                        + (value.isActive() ? "" : "  (inactive)");
            }
            @Override public Beneficiary fromString(String text) { throw new UnsupportedOperationException(); }
        });
        picker.setItems(FXCollections.observableArrayList(choices));
        picker.setPromptText("Select a beneficiary");
        choices.stream().filter(Beneficiary::isActive).findFirst().ifPresent(picker::setValue);
    }

    static void metric(HBox row, String title, BigDecimal value, BootstrapIcons symbol, String color) {
        metric(row, title, value, symbol, color, false);
    }

    static void metric(HBox row, String title, BigDecimal value, BootstrapIcons symbol, String color, boolean masked) {
        Label number = text(masked ? "৳ ••••••" : money(value), "metric-number");
        number.setTooltip(new Tooltip(number.getText()));
        number.setMinWidth(0);
        Label heading = text(title, "metric-title");
        heading.setMinWidth(0);
        heading.setWrapText(true);
        VBox labels = new VBox(2, heading, number);
        labels.setMinWidth(0);
        HBox card = new HBox(16, icon(symbol, 36), labels);
        card.getStyleClass().addAll("metric", color);
        card.setMinWidth(0);
        card.setPrefWidth(1);
        HBox.setHgrow(card, Priority.ALWAYS);
        row.getChildren().add(card);
    }
}
