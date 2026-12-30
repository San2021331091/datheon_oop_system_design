package com.finora.ui.controller;

import com.finora.domain.*;
import com.finora.service.ReportService;
import com.finora.ui.navigation.*;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.StringConverter;
import org.kordamp.ikonli.bootstrapicons.BootstrapIcons;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import static com.finora.domain.TransactionType.*;
import static com.finora.ui.controller.Views.*;
import static org.kordamp.ikonli.bootstrapicons.BootstrapIcons.*;

@Component @Scope("prototype")
public class DashboardController {
    @FXML private HBox metrics, actions;
    @FXML private VBox rows;
    @FXML private Label overview, myAccounts, recentHeading, quick;
    @FXML private TableView<LedgerTransaction> recent;
    @FXML private ComboBox<String> period;
    @FXML private Button hideToggle;
    private ReportService.Snapshot lastData;
    private boolean masked;
    @FXML private AreaChart<String, Number> chart;
    private final ReportService reports;
    private final Workspace workspace;

    public DashboardController(ReportService reports, Workspace workspace) {
        this.reports = reports;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        overview.setGraphic(icon(BAR_CHART_FILL, 18));
        recentHeading.setGraphic(icon(CLOCK_HISTORY, 18));
        myAccounts.setGraphic(icon(CREDIT_CARD, 19));
        quick.setGraphic(icon(LIGHTNING_FILL, 18));
        ledgerTable(recent, Map.of(), false);
        recent.fixedCellSizeProperty().bind(recent.heightProperty().subtract(33).divide(5).map(
                height -> Math.max(25, Math.floor(height.doubleValue()))));
        action("Create\nAccount", PLUS, "green", workspace::createAccount);
        action("Send\nMoney", CASH_STACK, "blue", () -> workspace.show(Page.PAYMENTS));
        action("Pay\nBill", RECEIPT, "orange", () -> workspace.show(Page.PAYMENTS));
        action("Cards &\nLoans", CREDIT_CARD_FILL, "purple", () -> workspace.show(Page.PRODUCTS));
        action("View\nReports", BAR_CHART_FILL, "teal", () -> workspace.show(Page.REPORTS));
        period.getItems().setAll("Last 3 Months", "Last 6 Months", "Last 12 Months");
        period.getSelectionModel().select(1);
        period.setOnAction(event -> refresh());
        compactAxis((NumberAxis) chart.getYAxis());
        refresh();
    }

    static void compactAxis(NumberAxis axis) {
        var format = NumberFormat.getCompactNumberInstance(Locale.US, NumberFormat.Style.SHORT);
        format.setMaximumFractionDigits(1);
        axis.setTickLabelFormatter(new StringConverter<>() {
            @Override public String toString(Number value) { return format.format(value); }
            @Override public Number fromString(String text) { throw new UnsupportedOperationException(); }
        });
    }

    private void refresh() {
        int months = switch (period.getSelectionModel().getSelectedIndex()) { case 0 -> 3; case 2 -> 12; default -> 6; };
        workspace.load(() -> reports.summary(months), data -> {
            lastData = data;
            renderMetrics(data);
            recent.getItems().setAll(data.recent());
            rows.getChildren().clear();
            data.accounts().stream().limit(3).forEach(this::accountRow);
            if (data.accounts().isEmpty()) rows.getChildren().add(text("Create an account to get started.", "muted"));

            XYChart.Series<String, Number> series = new XYChart.Series<>();
            var format = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
            data.balances().forEach((month, amount) -> series.getData().add(new XYChart.Data<>(month.format(format), amount)));
            chart.getData().clear();
            chart.getData().add(series);
            for (var point : series.getData()) {
                Tooltip.install(point.getNode(), new Tooltip(point.getXValue() + "  " + money((BigDecimal) point.getYValue())));
            }
        });
    }

    private void renderMetrics(ReportService.Snapshot data) {
        metrics.getChildren().clear();
        metric(metrics, "Total Balance", data.balance(), WALLET_FILL, "blue", masked);
        metric(metrics, "Total Deposits", data.totals().get(DEPOSIT), ARROW_DOWN_CIRCLE_FILL, "green", masked);
        metric(metrics, "Total Withdrawals", data.totals().get(WITHDRAWAL), ARROW_UP_CIRCLE_FILL, "orange", masked);
        metric(metrics, "Interest Earned", data.totals().get(INTEREST), PERCENT, "purple", masked);
    }

    @FXML private void toggleBalances() {
        masked = !masked;
        hideToggle.setText(masked ? "Show balances" : "Hide balances");
        if (lastData != null) {
            renderMetrics(lastData);
            rows.getChildren().clear();
            lastData.accounts().stream().limit(3).forEach(this::accountRow);
            if (lastData.accounts().isEmpty()) rows.getChildren().add(text("Create an account to get started.", "muted"));
        }
    }

    private void accountRow(Account account) {
        var symbol = switch (account.type()) {
            case SAVINGS -> CASH_STACK;
            case CHECKING -> CREDIT_CARD_FILL;
            case HIGH_YIELD -> GRAPH_UP;
        };
        var graphic = icon(symbol, 24);
        graphic.getStyleClass().add(switch (account.type()) {
            case SAVINGS -> "savings-icon";
            case CHECKING -> "checking-icon";
            case HIGH_YIELD -> "yield-icon";
        });
        Label title = text(account.type() + " Account", "strong");
        title.setMinHeight(22); title.setPrefHeight(22); title.setAlignment(Pos.CENTER_LEFT);
        Label policy = text(shortPolicy(account), "small");
        policy.setMinHeight(18); policy.setPrefHeight(18); policy.setAlignment(Pos.CENTER_LEFT);
        VBox name = new VBox(2, title, policy);
        name.setAlignment(Pos.CENTER_LEFT);
        name.setMinWidth(0);
        name.setMinHeight(42); name.setPrefHeight(42); name.setMaxHeight(42);
        HBox.setHgrow(name, Priority.ALWAYS);
        Button details = new Button("Details");
        details.setMinWidth(78); details.setPrefWidth(86);
        details.setOnAction(event -> workspace.details(account.getId()));
        details.getStyleClass().add("details");
        var balance = text(masked ? "৳ ••••••" : money(account.getBalance()), "row-balance");
        balance.setMinWidth(Region.USE_PREF_SIZE);
        balance.setTooltip(new Tooltip(account.getAccountNumber() + " · " + account.getAccountHolderName()));
        HBox row = new HBox(12, graphic, name, balance, details);
        row.getStyleClass().add("account-row");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setMinHeight(64);
        row.setPrefHeight(64);
        VBox.setVgrow(row, Priority.NEVER);
        rows.getChildren().add(row);
    }

    private void action(String name, BootstrapIcons symbol, String color, Runnable run) {
        Button button = new Button(name, icon(symbol, 28));
        button.getStyleClass().addAll("action", color);
        button.setContentDisplay(ContentDisplay.TOP);
        button.setOnAction(event -> run.run());
        button.setPrefWidth(1);
        button.setMinWidth(0);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setMaxHeight(118);
        button.setPrefHeight(110);
        HBox.setHgrow(button, Priority.ALWAYS);
        actions.getChildren().add(button);
    }

    @FXML private void ledger() { workspace.history(null); }
}
